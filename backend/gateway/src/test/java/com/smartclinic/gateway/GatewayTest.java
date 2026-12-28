package com.smartclinic.gateway;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/** Small web servers stand in for the real services and answer with what they received. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayTest {

    private static final HttpServer SCHEDULING = echo("scheduling");
    private static final HttpServer IDENTITY = echo("identity");
    private static final HttpServer BILLING = echo("billing");
    private static final HttpServer PATIENT = echo("patient");
    private static final HttpServer NOTIFICATION = echo("notification");

    @LocalServerPort
    int port;

    private final HttpClient client = HttpClient.newHttpClient();

    @DynamicPropertySource
    static void services(DynamicPropertyRegistry registry) {
        registry.add("app.services.scheduling", () -> "http://localhost:" + SCHEDULING.getAddress().getPort());
        registry.add("app.services.identity", () -> "http://localhost:" + IDENTITY.getAddress().getPort());
        registry.add("app.services.billing", () -> "http://localhost:" + BILLING.getAddress().getPort());
        registry.add("app.services.patient", () -> "http://localhost:" + PATIENT.getAddress().getPort());
        registry.add("app.services.notification", () -> "http://localhost:" + NOTIFICATION.getAddress().getPort());
    }

    @AfterAll
    static void stop() {
        SCHEDULING.stop(0);
        IDENTITY.stop(0);
        BILLING.stop(0);
        PATIENT.stop(0);
        NOTIFICATION.stop(0);
    }

    @Test
    void eachPathGoesToItsService() throws Exception {
        assertThat(send(to("/api/v1/notifications")).body()).startsWith("notification GET /api/v1/notifications ");
        assertThat(send(to("/api/v1/notifications/1/read").POST(HttpRequest.BodyPublishers.noBody())).body())
                .startsWith("notification POST /api/v1/notifications/1/read ");
        assertThat(send(to("/api/v1/invoices?page=1")).body()).startsWith("billing GET /api/v1/invoices?page=1 ");
        assertThat(send(to("/api/v1/patients?query=Asha%20P").POST(HttpRequest.BodyPublishers.ofString("body"))).body())
                .startsWith("patient POST /api/v1/patients?query=Asha%20P body ");
        assertThat(send(to("/api/v1/visits/queue")).body()).startsWith("patient GET /api/v1/visits/queue ");
        assertThat(send(to("/api/v1/doctors")).body()).startsWith("scheduling GET /api/v1/doctors ");
        assertThat(send(to("/api/v1/me")).body()).startsWith("identity GET /api/v1/me ");
        assertThat(send(to("/api/v1/auth/demo-accounts")).body()).startsWith("identity GET ");
    }

    @Test
    void everyRequestGetsAnIdForTheLogs() throws Exception {
        assertThat(send(to("/api/v1/doctors")).body()).containsPattern("id=[0-9a-f-]{36}$");
        assertThat(send(to("/api/v1/doctors").header("X-Request-Id", "known-1")).body()).endsWith("id=known-1");
    }

    @Test
    void cookiesPassInBothDirections() throws Exception {
        HttpResponse<String> response = send(to("/api/v1/auth/refresh").header("Cookie", "refresh_token=abc"));

        assertThat(response.body()).contains("cookie=refresh_token=abc");
        assertThat(response.headers().allValues("Set-Cookie")).containsExactly("a=1", "b=2");
    }

    @Test
    void internalPathsAreClosed() throws Exception {
        assertThat(send(to("/oauth2/jwks")).statusCode()).isEqualTo(404);
        assertThat(send(to("/api/v1/unknown")).statusCode()).isEqualTo(404);
        assertThat(send(to("/health")).body()).isEqualTo("OK");
    }

    @Test
    void aFalseTokenIsStoppedHereButDoesNotBlockTheLoginPages() throws Exception {
        HttpResponse<String> response = send(to("/api/v1/doctors").header("Authorization", "Bearer made.up.token"));
        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.body()).contains("\"code\":\"UNAUTHORIZED\"");

        assertThat(send(to("/api/v1/auth/refresh").header("Authorization", "Bearer made.up.token")).statusCode()).isEqualTo(200);
    }

    @Test
    void onlyKnownWebsitesMayCall() throws Exception {
        assertThat(send(to("/api/v1/doctors").header("Origin", "http://localhost:5173")).statusCode()).isEqualTo(200);
        assertThat(send(to("/api/v1/doctors").header("Origin", "https://evil.example")).statusCode()).isEqualTo(403);
    }

    private HttpRequest.Builder to(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
    }

    private HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static HttpServer echo(String name) {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/", exchange -> answer(name, exchange));
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void answer(String name, HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes());
        byte[] answer = "%s %s %s %s cookie=%s id=%s".formatted(name, exchange.getRequestMethod(), exchange.getRequestURI(), body,
                exchange.getRequestHeaders().getFirst("Cookie"),
                exchange.getRequestHeaders().getFirst("X-Request-Id")).getBytes();
        exchange.getResponseHeaders().add("Set-Cookie", "a=1");
        exchange.getResponseHeaders().add("Set-Cookie", "b=2");
        exchange.sendResponseHeaders(200, answer.length);
        exchange.getResponseBody().write(answer);
        exchange.close();
    }
}
