package com.example.scheduler;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;

class MemberIntegrationTest extends WebIntegrationTest {
    @Autowired PasswordEncoder encoder;

    // 가입 후 로그인하면 내 일정이 보이고, 로그아웃 후 다시 접근하면 로그인 화면으로 이동한다.
    @Test
    void signupLoginAndLogout() throws Exception {
        assertThat(get("/").body()).contains("/signup", "/login");
        register();
        assertThat(get("/?registered").body()).contains("회원가입이 완료되었습니다");
        login();
        assertThat(get(LIST).body()).contains("등록한 일정이 없습니다");
        assertThat(submit(LIST, "/logout", Map.of()).statusCode()).isEqualTo(302);
        assertRedirectTo(get(LIST), "/");
    }

    // 비밀번호가 틀리면 로그인에 실패하고 내 일정에 접근할 수 없다.
    @Test
    void wrongPasswordDoesNotOpenSchedules() throws Exception {
        register();
        assertRedirectTo(submit("/", "/login", Map.of("email", EMAIL, "password", "wrong-password")), "/?error");
        assertRedirectTo(get(LIST), "/");
    }

    // 가입한 이메일의 대소문자만 바꿔 제출해도 폼에 중복 오류가 표시되고 회원 수는 그대로다.
    @Test
    void duplicateFormShowsError() throws Exception {
        register();
        var response = submit("/signup", "/signup", Map.of("email", "Member@example.com",
                "password", PASSWORD, "name", "다른 이름"));
        assertThat(response.body()).contains("이미 가입된 이메일입니다");
        assertThat(members.count()).isOne();
    }

    // 가입 API는 이메일을 소문자로 저장하고 비밀번호를 해시 처리하며, 응답에서 원문과 해시를 제외한다.
    @Test
    void apiNormalizesEmailAndProtectsPassword() throws Exception {
        var response = post("/api/members", "application/json", """
                {"email":"Member@Example.com","password":"test-password","name":"회원"}
                """);
        assertThat(response.statusCode()).isEqualTo(201);
        var member = members.findByEmail(EMAIL).orElseThrow();
        assertThat(encoder.matches(PASSWORD, member.getPasswordHash())).isTrue();
        assertThat(response.body()).contains(EMAIL, "회원", "createdAt")
                .doesNotContain("password", member.getPasswordHash());
    }

    // 이미 가입한 이메일로 API를 호출하면 HTTP 409를 반환하고 회원을 추가하지 않는다.
    @Test
    void duplicateApiSignupReturnsConflict() throws Exception {
        register();
        var response = post("/api/members", "application/json", """
                {"email":"member@example.com","password":"test-password","name":"회원"}
                """);
        assertThat(response.statusCode()).isEqualTo(409);
        assertThat(members.count()).isOne();
    }

    // 잘못된 이메일, 짧은 비밀번호, 공백 이름을 보내면 HTTP 400을 반환하고 회원을 저장하지 않는다.
    @Test
    void invalidApiSignupReturnsBadRequest() throws Exception {
        var response = post("/api/members", "application/json", """
                {"email":"invalid","password":"short","name":" "}
                """);
        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(members.count()).isZero();
    }
}
