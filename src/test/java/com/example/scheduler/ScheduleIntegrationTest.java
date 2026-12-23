package com.example.scheduler;

import com.example.scheduler.model.Member;
import com.example.scheduler.model.Schedule;
import com.example.scheduler.model.ScheduleVisibility;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class ScheduleIntegrationTest extends WebIntegrationTest {
    private static final String START = "2026-12-23T10:00";
    private static final String END = "2026-12-23T11:00";
    private static final Map<String, String> EVENT = Map.of("title", "개발 회의", "description", "일정 검토",
            "startsAt", START, "endsAt", END);

    @BeforeEach
    void signIn() throws Exception {
        register();
        login();
    }

    private String createEvent() throws Exception {
        assertRedirectTo(submit(LIST, LIST, EVENT), LIST);
        var events = schedules.findAll();
        assertThat(events).hasSize(1);
        assertThat(events.getFirst().getVisibility()).isEqualTo(ScheduleVisibility.SHARED);
        return LIST + "/" + events.getFirst().getId();
    }

    // 새 일정은 기본 공유 상태이며, 수정한 내용과 숨김 설정이 목록에 반영되고 삭제 후에는 DB에서 사라진다.
    @Test
    void createUpdateHideAndDelete() throws Exception {
        String path = createEvent();
        assertThat(get(LIST).body()).contains("개발 회의", "일정 검토", "공유");
        assertRedirectTo(submit(path + "/edit", path, Map.of("title", "개인 일정", "hidden", "true",
                "startsAt", END, "endsAt", "2026-12-23T12:00")), LIST);
        assertThat(get(LIST).body()).contains("개인 일정", "2026-12-23 12:00", ">숨김<")
                .doesNotContain("개발 회의");
        assertThat(schedules.findAll().getFirst().getVisibility()).isEqualTo(ScheduleVisibility.HIDDEN);
        assertRedirectTo(submit(LIST, path + "/delete", Map.of()), LIST);
        assertThat(schedules.count()).isZero();
    }

    // 수정 폼의 시작·종료 시각이 브라우저의 datetime-local 입력 형식으로 채워진다.
    @Test
    void editFormPreservesLocalDateTimes() throws Exception {
        var page = get(createEvent() + "/edit");
        assertThat(page.statusCode()).isEqualTo(200);
        assertThat(page.body()).contains("value=\"" + START + "\"", "value=\"" + END + "\"");
    }

    // 종료 시각이 시작 시각과 같거나 더 이르면 오류 메시지를 표시하고 일정을 저장하지 않는다.
    @ParameterizedTest
    @ValueSource(strings = {START, "2026-12-23T09:00"})
    void rejectsNonPositiveDuration(String end) throws Exception {
        var response = submit(LIST, LIST, Map.of("title", "회의", "startsAt", START, "endsAt", end));
        assertThat(response.body()).contains("종료 시각은 시작 시각보다 뒤여야 합니다");
        assertThat(schedules.count()).isZero();
    }

    // CSRF 토큰 없이 삭제를 요청하면 HTTP 403을 반환하고 일정을 유지한다.
    @Test
    void missingCsrfTokenPreventsDeletion() throws Exception {
        String path = createEvent();
        assertThat(post(path + "/delete", "application/x-www-form-urlencoded", "").statusCode()).isEqualTo(403);
        assertThat(schedules.count()).isOne();
    }

    // 다른 회원의 일정은 내 목록에 보이지 않으며, ID로 수정 화면 조회·수정·삭제를 시도해도 HTTP 404를 반환한다.
    @Test
    void anotherMembersEventIsNotListedEditableOrDeletable() throws Exception {
        var other = members.save(new Member("other@example.com", "unused", "다른 회원"));
        var event = schedules.save(new Schedule(other, "다른 회원 일정", null,
                Instant.parse("2026-12-23T10:00:00Z"), Instant.parse("2026-12-23T11:00:00Z")));
        String path = LIST + "/" + event.getId();
        assertThat(get(LIST).body()).doesNotContain(event.getTitle());
        assertThat(get(path + "/edit").statusCode()).isEqualTo(404);
        assertThat(submit(LIST, path, EVENT).statusCode()).isEqualTo(404);
        assertThat(submit(LIST, path + "/delete", Map.of()).statusCode()).isEqualTo(404);
        assertThat(schedules.findById(event.getId()).orElseThrow().getTitle()).isEqualTo(event.getTitle());
    }
}
