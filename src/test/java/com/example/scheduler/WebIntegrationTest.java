package com.example.scheduler;

import com.example.scheduler.repository.MemberRepository;
import com.example.scheduler.repository.MemberConnectionRepository;
import com.example.scheduler.repository.ScheduleRepository;
import java.io.IOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.address=127.0.0.1",
        "spring.datasource.url=jdbc:h2:mem:scheduler_test",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
abstract class WebIntegrationTest {
    static final String EMAIL = "member@example.com";
    static final String PASSWORD = "test-password";
    static final String LIST = "/schedules";
    private static final Pattern CSRF = Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"");

    @Autowired MemberRepository members;
    @Autowired MemberConnectionRepository connections;
    @Autowired ScheduleRepository schedules;
    @Value("${local.server.port}") int port;

    private final HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();

    @AfterEach
    void cleanUp() {
        client.close();
        schedules.deleteAll();
        connections.deleteAll();
        members.deleteAll();
    }

    HttpResponse<String> get(String path) throws Exception {
        return send(request(path).GET());
    }

    HttpResponse<String> post(String path, String type, String body) throws Exception {
        return send(request(path).header("Content-Type", type).POST(HttpRequest.BodyPublishers.ofString(body)));
    }

    HttpResponse<String> submit(String page, String action, Map<String, String> fields) throws Exception {
        var response = get(page);
        assertThat(response.statusCode()).as(page).isEqualTo(200);
        var token = CSRF.matcher(response.body());
        assertThat(token.find()).as("CSRF token on %s", page).isTrue();
        var body = fields.entrySet().stream()
                .map(e -> e.getKey() + "=" + URLEncoder.encode(e.getValue(), UTF_8))
                .collect(Collectors.joining("&"));
        return post(action, "application/x-www-form-urlencoded",
                "_csrf=" + URLEncoder.encode(token.group(1), UTF_8) + (body.isEmpty() ? "" : "&" + body));
    }

    void register() throws Exception {
        assertRedirectTo(submit("/signup", "/signup", Map.of("email", EMAIL, "password", PASSWORD, "name", "회원")),
                "/?registered");
    }

    void login() throws Exception {
        assertRedirectTo(submit("/", "/login", Map.of("email", EMAIL, "password", PASSWORD)), LIST);
    }

    void assertRedirectTo(HttpResponse<String> response, String target) {
        assertThat(response.statusCode()).isEqualTo(302);
        var uri = URI.create(response.headers().firstValue("Location").orElseThrow());
        assertThat(uri.getPath() + (uri.getQuery() == null ? "" : "?" + uri.getQuery())).isEqualTo(target);
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).timeout(Duration.ofSeconds(10));
    }

    private HttpResponse<String> send(HttpRequest.Builder request) throws IOException, InterruptedException {
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString(UTF_8));
    }
}
