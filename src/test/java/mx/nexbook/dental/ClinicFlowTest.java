package mx.nexbook.dental;

import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ClinicFlowTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String PASSWORD = UUID.randomUUID().toString();
    private static PostgreSQLContainer database;
    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void connect(DynamicPropertyRegistry config) {
        String testUrl = System.getenv("NEXBOOK_TEST_DB_URL");
        if (testUrl == null) {
            database = new PostgreSQLContainer("postgres:18-alpine");
            database.start();
            config.add("spring.datasource.url", database::getJdbcUrl);
            config.add("spring.datasource.username", database::getUsername);
            config.add("spring.datasource.password", database::getPassword);
        } else {
            config.add("spring.datasource.url", () -> testUrl);
            config.add("spring.datasource.username", () -> System.getenv("NEXBOOK_TEST_DB_USER"));
            config.add("spring.datasource.password", () -> System.getenv("NEXBOOK_TEST_DB_PASSWORD"));
        }
    }

    @AfterAll
    static void stopContainer() {
        if (database != null) database.stop();
    }

    @Test
    void patientDirectoryIsIsolatedAndRejectsStaleEdits() throws Exception {
        Browser north = registeredClinic();
        Browser south = registeredClinic();
        JsonNode patient = north.json("POST", "/patients", Map.of("name", "Paciente ficticio"), 201);
        String path = "/patients/" + patient.get("id").asString();
        assertThat(north.get("/patients?q=FICTICIO").get("total").asLong()).isEqualTo(1);
        assertThat(south.get("/patients").get("total").asLong()).isZero();
        var update = Map.of("name", "Nombre actualizado", "version", patient.get("version").asLong());
        south.json("PUT", path, update, 404);
        north.json("PUT", path, update, 200);
        north.json("PUT", path, update, 409);
        assertThat(north.get("/patients?q=ficticio").get("items")).isEmpty();
    }

    @Test
    void receptionCanCreatePatientsButOnlyAdminCanManageMembers() throws Exception {
        Browser admin = registeredClinic();
        String email = email();
        admin.json("POST", "/members", credentials(email), 201);
        assertThat(admin.get("/members")).hasSize(2);
        Browser reception = new Browser();
        reception.login(email, 204);
        assertThat(reception.get("/session").get("role").asString()).isEqualTo("RECEPTION");
        reception.json("POST", "/patients", Map.of("name", "Prueba recepción"), 201);
        assertThat(admin.get("/patients").get("total").asLong()).isEqualTo(1);
        assertThat(reception.send("GET", "/members", null, null, false).statusCode()).isEqualTo(403);
        reception.json("POST", "/members", credentials(email()), 403);
    }

    @Test
    void anonymousRequestsCsrfAndLogoutRespectSessionBoundary() throws Exception {
        Browser guest = new Browser();
        assertThat(guest.send("GET", "/patients", null, null, false).statusCode()).isEqualTo(401);
        assertThat(guest.send("POST", "/clinics", "{}", "application/json", false).statusCode()).isEqualTo(403);
        guest.login(email(), 401);
        Browser admin = registeredClinic();
        assertThat(admin.send("POST", "/patients", "{}", "application/json", false).statusCode()).isEqualTo(403);
        assertThat(admin.send("POST", "/logout", "", null, true).statusCode()).isEqualTo(204);
        assertThat(admin.send("GET", "/session", null, null, false).statusCode()).isEqualTo(401);
    }

    @Test
    void invalidInputAndDuplicateAccountsAreRejected() throws Exception {
        Browser admin = registeredClinic();
        admin.json("POST", "/patients", Map.of("name", "  "), 400);
        String email = admin.get("/session").get("email").asString();
        admin.json("POST", "/clinics", Map.of("clinicName", "Otra demo", "credentials", credentials(email)), 409);
        admin.json("POST", "/members", Map.of("email", email(), "password", "corta"), 400);
        assertThat(admin.get("/members")).hasSize(1);
    }

    @Test
    void dentistDirectoryRetainsIdentityAndEnforcesClinicAndRoleScope() throws Exception {
        Browser admin = registeredClinic();
        Browser otherAdmin = registeredClinic();
        admin.json("POST", "/dentists", Map.of("name", " "), 400);
        JsonNode dentist = admin.json("POST", "/dentists", Map.of("name", "  Profesional ficticio  "), 201);
        String id = dentist.get("id").asString();
        String path = "/dentists/" + id + "/inactive";
        assertThat(dentist.get("name").asString()).isEqualTo("Profesional ficticio");
        assertThat(dentist.get("active").asBoolean()).isTrue();
        assertThat(otherAdmin.get("/dentists")).isEmpty();
        otherAdmin.json("PUT", path, Map.of(), 404);

        String email = email();
        admin.json("POST", "/members", credentials(email), 201);
        Browser reception = new Browser();
        reception.login(email, 204);
        assertThat(reception.get("/dentists").get(0).get("id").asString()).isEqualTo(id);
        reception.json("POST", "/dentists", Map.of("name", "Fuera de permiso"), 403);
        reception.json("PUT", path, Map.of(), 403);
        admin.json("PUT", path, Map.of(), 204);
        admin.json("PUT", path, Map.of(), 204);
        assertThat(reception.get("/dentists")).isEmpty();
        JsonNode retained = admin.get("/dentists").get(0);
        assertThat(retained.get("id").asString()).isEqualTo(id);
        assertThat(retained.get("active").asBoolean()).isFalse();
    }

    @Test
    void openApiDescribesThePatientDirectory() throws Exception {
        var response = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/v3/api-docs")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(JSON.readTree(response.body()).get("paths").has("/api/patients")).isTrue();
    }

    private Browser registeredClinic() throws Exception {
        Browser user = new Browser();
        String email = email();
        user.json("POST", "/clinics", Map.of("clinicName", "Consultorio de prueba",
                "credentials", credentials(email)), 201);
        user.login(email, 204);
        assertThat(user.get("/session").get("email").asString()).isEqualTo(email);
        return user;
    }

    private static String email() { return UUID.randomUUID() + "@example.test"; }

    private static Map<String, String> credentials(String email) {
        return Map.of("email", email, "password", PASSWORD);
    }

    private class Browser {
        private final HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();

        void login(String email, int status) throws Exception {
            String form = "email=" + URLEncoder.encode(email, StandardCharsets.UTF_8) + "&password=" + PASSWORD;
            assertThat(send("POST", "/login", form, "application/x-www-form-urlencoded", true).statusCode())
                    .isEqualTo(status);
        }

        JsonNode get(String path) throws Exception {
            var response = send("GET", path, null, null, false);
            assertThat(response.statusCode()).isEqualTo(200);
            return JSON.readTree(response.body());
        }

        JsonNode json(String method, String path, Object body, int status) throws Exception {
            var response = send(method, path, JSON.writeValueAsString(body), "application/json", true);
            assertThat(response.statusCode()).as("%s %s: %s", method, path, response.body()).isEqualTo(status);
            return response.body().isBlank() ? JSON.nullNode() : JSON.readTree(response.body());
        }

        HttpResponse<String> send(String method, String path, String body, String type, boolean csrf) throws Exception {
            var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api" + path));
            if (csrf) request.header("X-CSRF-TOKEN", get("/csrf").get("token").asString());
            if (type != null) request.header("Content-Type", type);
            var payload = body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body);
            return client.send(request.method(method, payload).build(), HttpResponse.BodyHandlers.ofString());
        }
    }
}
