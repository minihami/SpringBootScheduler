package com.example.scheduler;

import com.example.scheduler.model.Member;
import com.example.scheduler.model.MemberConnection;
import com.example.scheduler.service.MemberConnectionService;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static com.example.scheduler.model.ConnectionStatus.*;
import static org.assertj.core.api.Assertions.assertThat;

class MemberConnectionIntegrationTest extends WebIntegrationTest {
    private static final String PAGE = "/connections";
    private static final String OTHER = "other@example.com";
    private static final String THIRD = "third@example.com";
    @Autowired MemberConnectionService service;

    @BeforeEach
    void prepare() throws Exception {
        register();
        String hash = members.findByEmail(EMAIL).orElseThrow().getPasswordHash();
        members.save(new Member(OTHER, hash, "영희"));
        members.save(new Member(THIRD, hash, "민수"));
    }

    private void switchTo(String email) throws Exception {
        assertThat(submit(PAGE, "/logout", Map.of()).statusCode()).isEqualTo(302);
        assertRedirectTo(submit("/", "/login", Map.of("email", email, "password", PASSWORD)), LIST);
    }

    private void request(String target, int expected) throws Exception {
        var response = submit(PAGE, PAGE + "/request", Map.of("email", target));
        assertThat(response.statusCode()).isEqualTo(expected);
        if (expected == 302) assertRedirectTo(response, PAGE);
    }

    private MemberConnection connection() {
        assertThat(connections.count()).isOne();
        return connections.findAll().getFirst();
    }

    private void act(String action, int expected) throws Exception {
        var response = submit(PAGE, PAGE + "/" + connection().getId() + "/" + action, Map.of());
        assertThat(response.statusCode()).as(action).isEqualTo(expected);
        if (expected == 302) assertRedirectTo(response, PAGE);
    }

    // 로그인해야 목록과 검색을 이용할 수 있으며 CSRF 토큰 없는 요청은 거부한다.
    @Test
    void requiresLoginAndCsrf() throws Exception {
        assertRedirectTo(get(PAGE), "/");
        assertRedirectTo(get(PAGE + "/search?email=" + OTHER), "/");
        login();
        assertThat(post(PAGE + "/request", "application/x-www-form-urlencoded", "email=" + OTHER)
                .statusCode()).isEqualTo(403);
        assertThat(connections.count()).isZero();
    }

    // 이메일 전체가 일치하는 회원만 검색하고 자기 자신과 미가입자에게는 요청할 수 없다.
    @Test
    void searchAndValidateTarget() throws Exception {
        login();
        assertThat(get(LIST).body()).contains(PAGE);
        assertThat(get(PAGE + "/search?email=Other@example.com").body())
                .contains("영희", OTHER, PAGE + "/request").doesNotContain(THIRD);
        assertThat(get(PAGE + "/search?email=other").body()).contains("올바른 이메일");
        assertThat(get(PAGE + "/search?email=none@example.com").body()).contains("가입한 회원이 없습니다");
        request(EMAIL, 400);
        request("invalid", 400);
        request("none@example.com", 404);
        assertThat(connections.count()).isZero();
    }

    // 양쪽 목록과 중복 차단을 확인하고 수락 후 요청자가 연결을 해제한다.
    @Test
    void acceptAndDisconnect() throws Exception {
        login();
        request(OTHER, 302);
        assertThat(get(PAGE).body()).contains(OTHER, "/cancel").doesNotContain("/accept");
        request(OTHER, 409);
        switchTo(OTHER);
        assertThat(get(PAGE).body()).contains(EMAIL, "/accept", "/reject").doesNotContain("/cancel");
        request(EMAIL, 409);
        act("accept", 302);
        assertThat(connection().getStatus()).isEqualTo(ACCEPTED);
        assertThat(connection().getRespondedAt()).isNotNull();
        assertThat(get(PAGE).body()).contains(EMAIL, "/disconnect");
        act("accept", 409);
        request(EMAIL, 409);
        switchTo(EMAIL);
        assertThat(get(PAGE).body()).contains(OTHER, "/disconnect");
        act("disconnect", 302);
        assertThat(connection().getStatus()).isEqualTo(DISCONNECTED);
        assertThat(get(PAGE).body()).doesNotContain(OTHER);
    }

    // 거절·취소·해제 후 반대 방향으로도 같은 회원 쌍에 다시 요청할 수 있다.
    @Test
    void reusePairAfterClosedRequests() throws Exception {
        login();
        request(OTHER, 302);
        Long id = connection().getId();
        switchTo(OTHER);
        act("reject", 302);
        assertThat(connection().getStatus()).isEqualTo(REJECTED);
        request(EMAIL, 302);
        assertThat(connection().getRespondedAt()).isNull();
        act("cancel", 302);
        assertThat(connection().getStatus()).isEqualTo(CANCELED);
        request(EMAIL, 302);
        switchTo(EMAIL);
        act("accept", 302);
        act("disconnect", 302);
        request(OTHER, 302);
        assertThat(connection().getId()).isEqualTo(id);
        assertThat(connection().getStatus()).isEqualTo(PENDING);
    }

    // 요청 방향과 상태에 맞지 않는 동작 및 제3자의 모든 변경을 차단한다.
    @Test
    void enforceRolesAndState() throws Exception {
        login();
        request(OTHER, 302);
        act("accept", 403);
        act("reject", 403);
        act("disconnect", 409);
        switchTo(THIRD);
        assertThat(get(PAGE).body()).doesNotContain(EMAIL, OTHER);
        for (String action : new String[]{"accept", "reject", "cancel", "disconnect"}) act(action, 403);
        switchTo(OTHER);
        act("cancel", 403);
        act("accept", 302);
        switchTo(THIRD);
        act("disconnect", 403);
        assertThat(connection().getStatus()).isEqualTo(ACCEPTED);
    }

    // 두 회원이 동시에 서로에게 요청해도 대기 중인 연결은 하나만 생성된다.
    @Test
    void simultaneousOppositeRequests() throws Exception {
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> tryRequest(start, EMAIL, OTHER));
            var second = pool.submit(() -> tryRequest(start, OTHER, EMAIL));
            start.countDown();
            assertThat(first.get(10, TimeUnit.SECONDS)).isNotEqualTo(second.get(10, TimeUnit.SECONDS));
        }
        assertThat(connection().getStatus()).isEqualTo(PENDING);
    }

    private boolean tryRequest(CountDownLatch start, String from, String to) throws InterruptedException {
        start.await();
        try {
            service.request(from, to);
            return true;
        } catch (IllegalStateException duplicate) {
            return false;
        }
    }
}
