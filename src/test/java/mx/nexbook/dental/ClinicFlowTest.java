package mx.nexbook.dental;

import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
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
    void weeklyIntervalsAreScopedOrderedAndRejectConcurrentOverlap() throws Exception {
        Browser admin = registeredClinic();
        Browser second = new Browser();
        second.login(admin.get("/session").get("email").asString(), 204);
        assertThat(admin.get("/session").get("timeZone").asString()).isEqualTo("America/Mexico_City");
        String dentist = createNamed(admin, "/dentists");
        String path = "/dentists/" + dentist + "/availability";
        admin.json("POST", path, slot(1, "11:00", "10:00"), 400);
        admin.json("POST", path, slot(8, "10:00", "11:00"), 400);
        race(admin, second, path, slot(1, "09:00", "11:00"), slot(1, "10:00", "11:00"));
        String id = admin.json("POST", path, slot(1, "11:00", "12:00"), 201).get("id").asString();
        assertThat(admin.get(path)).hasSize(2);
        Browser outsider = registeredClinic();
        assertThat(outsider.send("GET", path, null, null, false).statusCode()).isEqualTo(404);
        outsider.json("DELETE", path + "/" + id, Map.of(), 404);
        String email = email();
        admin.json("POST", "/members", credentials(email), 201);
        Browser desk = new Browser();
        desk.login(email, 204);
        assertThat(desk.get(path)).hasSize(2);
        desk.json("POST", path, slot(2, "09:00", "10:00"), 403);
        desk.json("DELETE", path + "/" + id, Map.of(), 403);
        admin.json("DELETE", path + "/" + id, Map.of(), 204);
        assertThat(desk.get(path)).hasSize(1);
        admin.json("PUT", "/dentists/" + dentist + "/inactive", Map.of(), 204);
        assertThat(desk.send("GET", path, null, null, false).statusCode()).isEqualTo(404);
    }

    @Test
    void dailyAgendaValidatesAvailabilityAndKeepsCancelledAppointments() throws Exception {
        Browser admin = registeredClinic();
        Browser other = registeredClinic();
        String email = email();
        admin.json("POST", "/members", credentials(email), 201);
        Browser desk = new Browser();
        desk.login(email, 204);
        LocalDate date = LocalDate.now(ZoneId.of("America/Mexico_City")).plusDays(2);
        String day = "/appointments?date=" + date;
        String dentist = createNamed(admin, "/dentists"), patient = createNamed(admin, "/patients");
        String foreign = createNamed(other, "/patients");
        String path = "/dentists/" + dentist + "/availability";
        var booking = visit(date, dentist, patient, "09:00", "09:30");
        desk.json("POST", "/appointments", booking, 409);
        admin.json("POST", path, slot(date.getDayOfWeek().getValue(), "09:00", "12:00"), 201);
        desk.json("POST", "/appointments", visit(date, dentist, foreign, "09:00", "09:30"), 404);
        desk.json("POST", "/appointments", visit(date.minusWeeks(2), dentist, patient, "09:00", "09:30"), 400);
        String id = desk.json("POST", "/appointments", booking, 201).get("id").asString();
        desk.json("POST", "/appointments", visit(date, dentist, patient, "09:30", "10:00"), 201);
        assertThat(other.get(day)).isEmpty();
        other.json("PUT", "/appointments/" + id + "/cancelled", Map.of(), 404);
        desk.json("PUT", "/appointments/" + id + "/cancelled", Map.of(), 204);
        desk.json("POST", "/appointments", booking, 201);
        admin.json("PUT", "/dentists/" + dentist + "/inactive", Map.of(), 204);
        desk.json("POST", "/appointments", visit(date, dentist, patient, "11:00", "11:30"), 404);
        var rows = desk.get(day);
        assertThat(rows).hasSize(3);
        assertThat(rows.valueStream().filter(v -> v.get("cancelled").asBoolean()).count()).isEqualTo(1);
    }

    @Test
    void competingBookingsProtectBothDentistAndPatient() throws Exception {
        Browser a = registeredClinic(), b = new Browser();
        b.login(a.get("/session").get("email").asString(), 204);
        LocalDate date = LocalDate.now(ZoneId.of("America/Mexico_City")).plusDays(3);
        String d1 = createNamed(a, "/dentists"), d2 = createNamed(a, "/dentists");
        String p1 = createNamed(a, "/patients"), p2 = createNamed(a, "/patients");
        for (String dentist : java.util.List.of(d1, d2)) {
            a.json("POST", "/dentists/" + dentist + "/availability", slot(date.getDayOfWeek().getValue(), "08:00", "13:00"), 201);
        }
        race(a, b, "/appointments", visit(date, d1, p1, "09:00", "10:00"), visit(date, d1, p2, "09:30", "10:30"));
        race(a, b, "/appointments", visit(date, d1, p1, "11:00", "12:00"), visit(date, d2, p1, "11:30", "12:30"));
        assertThat(a.get("/appointments?date=" + date)).hasSize(2);
    }

    private String createNamed(Browser user, String path) throws Exception {
        return user.json("POST", path, Map.of("name", "Demo " + UUID.randomUUID()), 201).get("id").asString();
    }

    private static Map<String, Object> slot(int weekday, String start, String end) {
        return Map.of("weekday", weekday, "startsAt", start, "endsAt", end);
    }

    private static Map<String, String> visit(LocalDate date, String dentist, String patient, String start, String end) {
        return Map.of("date", date.toString(), "dentistId", dentist, "patientId", patient, "startsAt", start, "endsAt", end);
    }

    private void race(Browser a, Browser b, String path, Object first, Object second) throws Exception {
        var gate = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var left = pool.submit(() -> concurrentPost(a, gate, path, first));
            var right = pool.submit(() -> concurrentPost(b, gate, path, second));
            assertThat(java.util.List.of(left.get(30, TimeUnit.SECONDS), right.get(30, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(201, 409);
        }
    }

    private int concurrentPost(Browser user, CyclicBarrier gate, String path, Object body) throws Exception {
        gate.await(10, TimeUnit.SECONDS);
        return user.send("POST", path, JSON.writeValueAsString(body), "application/json", true).statusCode();
    }

    @Test
    void auditShowsSuccessfulWritesOnlyToTheOwningAdministrator() throws Exception {
        Browser admin = registeredClinic(), other = registeredClinic();
        admin.json("POST", "/patients", Map.of("name", " "), 400);
        String patient = createNamed(admin, "/patients");
        admin.json("PUT", "/patients/" + patient, Map.of("name","Paciente ficticio","phone","","version",0), 200);
        String email = email();
        admin.json("POST", "/members", credentials(email), 201);
        Browser staff = new Browser();
        staff.login(email, 204);
        assertThat(staff.send("GET", "/audit", null, null, false).statusCode()).isEqualTo(403);
        assertThat(other.get("/audit").get("items")).isEmpty();
        // The audit interceptor writes after the business response is completed.
        var items = admin.get("/audit").get("items");
        assertThat(items).hasSize(3);
        var change = items.valueStream().filter(e -> e.get("method").asString().equals("PUT")).findFirst().orElseThrow();
        assertThat(change.get("route").asString()).isEqualTo("/api/patients/{id}");
        assertThat(change.get("actor").asString()).isEqualTo(admin.get("/session").get("email").asString());
    }

    @Test
    void stockAndLaboratoryOrdersKeepTenantScopeAndValidTransitions() throws Exception {
        Browser admin=registeredClinic(), other=registeredClinic();
        String id=admin.json("POST","/materials",Map.of("name","Material ficticio"),201).get("id").asString();
        String path="/materials/"+id+"/movements/";
        var increase=Map.of("delta",6,"reason","Entrada demo");
        String movement=path+UUID.randomUUID();
        admin.json("PUT",movement,increase,204);
        admin.json("PUT",movement,increase,204);
        admin.json("PUT", movement, Map.of("delta", 5, "reason", "Entrada demo"), 409);
        admin.json("PUT", movement, Map.of("delta", 6, "reason", "Otra entrada"), 409);
        assertThat(admin.get("/materials").get(0).get("stock").asInt()).isEqualTo(6);
        admin.json("PUT",path+UUID.randomUUID(),Map.of("delta",-7,"reason","Salida"),409);
        other.json("PUT",movement,increase,404);
        assertThat(admin.get("/materials/"+id+"/movements")).hasSize(1);
        String order=admin.json("POST","/lab-orders",Map.of("supplier","Lab demo","description","Pedido ficticio"),201).get("id").asString();
        String stage="/lab-orders/"+order+"/stage";
        admin.json("PUT",stage,Map.of("stage","DELIVERED"),409);
        other.json("PUT",stage,Map.of("stage","RECEIVED"),404);
        admin.json("PUT",stage,Map.of("stage","RECEIVED"),204);
        admin.json("PUT",stage,Map.of("stage","DELIVERED"),204);
        admin.json("PUT", stage, Map.of("stage", "DELIVERED"), 204);
        admin.json("PUT", stage, Map.of("stage", "RECEIVED"), 409);
        assertThat(admin.get("/lab-orders").get(0).get("stage").asString()).isEqualTo("DELIVERED");
    }

    @Test
    void treatmentFreezesPricesAndProtectsBalances() throws Exception {
        Browser admin = registeredClinic(), other = registeredClinic();
        String dentist = createNamed(admin, "/dentists"), email = email();
        admin.json("POST", "/dentists/" + dentist + "/account", credentials(email), 201);
        Browser clinician = new Browser();
        clinician.login(email, 204);
        String patient = createNamed(admin, "/patients");
        String plans = "/clinical/patients/" + patient + "/plans";
        String service = admin.json("POST", "/services", Map.of("name","Servicio demo","priceMxn","125.05"), 201).get("id").asString();
        var input = Map.of("title","Plan ficticio","lines",java.util.List.of(Map.of("serviceId",service,"quantity",2,"version",0)));
        String id = clinician.json("POST", plans, input, 201).get("id").asString();
        String budget = "/budgets/" + id;
        admin.json("PUT", "/services/" + service, Map.of("name","Otro nombre","priceMxn","160.00","active",true,"version",0),200);
        clinician.json("POST", plans, input, 409);
        assertThat(clinician.get(plans)).hasSize(1);
        assertThat(clinician.get(plans + "/" + id).get("lines").get(0).get("name").asString()).isEqualTo("Servicio demo");
        assertThat(admin.get(budget).get("summary").get("total").decimalValue()).isEqualByComparingTo("250.10");
        other.json("PUT",budget+"/issued",Map.of(),404);
        String pay = budget + "/payments/" + UUID.randomUUID();
        admin.json("PUT",pay,Map.of("amount","100.05"),409);
        admin.json("PUT",budget+"/issued",Map.of(),204);
        admin.json("PUT",pay,Map.of("amount","100.05"),204);
        admin.json("PUT",pay,Map.of("amount","100.05"),204);
        admin.json("PUT",pay,Map.of("amount","100.00"),409);
        admin.json("PUT",budget+"/payments/"+UUID.randomUUID(),Map.of("amount","150.06"),409);
        var detail = admin.get(budget);
        assertThat(detail.get("payments")).hasSize(1);
        assertThat(detail.get("summary").get("balance").decimalValue()).isEqualByComparingTo("150.05");
        admin.json("PUT",budget+"/payments/"+UUID.randomUUID(),Map.of("amount","150.05"),204);
        assertThat(admin.get(budget).get("summary").get("balance").decimalValue()).isEqualByComparingTo("0.00");
        assertThat(admin.get("/reports/financial").get("paid").decimalValue()).isEqualByComparingTo("250.10");
        assertThat(other.get("/reports/financial").get("budgets").asLong()).isZero();
    }

    @Test
    void catalogProtectsPricesClinicBoundariesAndInactiveServices() throws Exception {
        Browser admin = registeredClinic(), foreign = registeredClinic();
        var input = Map.of("name", "Consulta ficticia", "priceMxn", "125.05");
        var service = admin.json("POST", "/services", input, 201);
        String path = "/services/" + service.get("id").asString();
        assertThat(service.get("priceMxn").decimalValue()).isEqualByComparingTo("125.05");
        assertThat(foreign.get("/services")).isEmpty();
        admin.json("POST", "/services", Map.of("name", "Demo", "priceMxn", "1.001"), 400);
        admin.json("POST", "/services", Map.of("name", "Demo", "priceMxn", "-0.01"), 400);
        var edit = Map.of("name", "Consulta", "priceMxn", "0.00", "active", false, "version", 0);
        foreign.json("PUT", path, edit, 404);
        String email = email();
        admin.json("POST", "/members", credentials(email), 201);
        Browser desk = new Browser();
        desk.login(email, 204);
        assertThat(desk.get("/services")).hasSize(1);
        desk.json("POST", "/services", input, 403);
        desk.json("PUT", path, edit, 403);
        admin.json("PUT", path, edit, 200);
        admin.json("PUT", path, edit, 409);
        assertThat(desk.get("/services")).isEmpty();
        assertThat(admin.get("/services").get(0).get("id").asString()).isEqualTo(service.get("id").asString());
    }

    @Test
    void odontogramKeepsEachToothHistoryAndRejectsStaleOrForeignWrites() throws Exception {
        Browser admin = registeredClinic(), other = registeredClinic();
        String dentist = createNamed(admin, "/dentists"), email = email();
        admin.json("POST", "/dentists/" + dentist + "/account", credentials(email), 201);
        Browser writer = new Browser(), secondSession = new Browser();
        writer.login(email, 204);
        secondSession.login(email, 204);
        String path = "/clinical/patients/" + createNamed(admin, "/patients") + "/odontogram";
        String foreign = "/clinical/patients/" + createNamed(other, "/patients") + "/odontogram";
        var first = Map.of("previousRevision", 0, "finding", "OBSERVATION", "detail", "Registro ficticio");
        var revised = Map.of("previousRevision", 1, "finding", "RESTORATION", "detail", "Segunda revisión");
        assertThat(writer.get(path)).isEmpty();
        writer.json("POST", path + "/59", first, 400);
        writer.json("POST", path + "/11", revised, 409);
        writer.json("POST", foreign + "/11", first, 404);
        admin.json("POST", path + "/11", first, 403);
        race(writer, secondSession, path + "/11", first, first);
        writer.json("POST", path + "/11", revised, 201);
        writer.json("POST", path + "/11", revised, 409);
        writer.json("POST", path + "/85", first, 201);
        var summary = secondSession.get(path);
        assertThat(summary).hasSize(2);
        assertThat(summary.get(0).get("finding").asString()).isEqualTo("RESTORATION");
        var history = writer.get(path + "/11").get("items");
        assertThat(history).hasSize(2);
        assertThat(history.get(0).get("revision").asInt()).isEqualTo(2);
        assertThat(history.get(1).get("detail").asString()).isEqualTo("Registro ficticio");
        assertThat(history.get(1).get("author").asString()).isNotBlank();
        assertThat(writer.get(path + "/85").get("items")).hasSize(1);
        assertThat(writer.send("GET", foreign, null, null, false).statusCode()).isEqualTo(404);
        admin.json("PUT", "/dentists/" + dentist + "/inactive", Map.of(), 204);
        assertThat(writer.send("GET", path, null, null, false).statusCode()).isEqualTo(403);
        writer.json("POST", path + "/85", revised, 403);
    }

    @Test
    void clinicalHistoryIsSharedWithinClinicAndRevokedOnDeactivation() throws Exception {
        Browser admin = registeredClinic();
        Browser foreign = registeredClinic();
        String writerId = createNamed(admin, "/dentists");
        String reviewerId = createNamed(admin, "/dentists");
        String patient = createNamed(admin, "/patients");
        String anotherPatient = createNamed(admin, "/patients");
        String path = "/clinical/patients/" + patient + "/notes";
        String foreignPath = "/clinical/patients/" + createNamed(foreign, "/patients") + "/notes";
        String email = email();
        String account = "/dentists/" + writerId + "/account";
        foreign.json("POST", account, credentials(email), 404);
        admin.json("POST", account, credentials(email), 201);
        admin.json("POST", account, credentials(email()), 409);
        Browser writer = new Browser();
        writer.login(email, 204);
        String reviewerEmail = email();
        admin.json("POST", "/dentists/" + reviewerId + "/account", credentials(reviewerEmail), 201);
        Browser reviewer = new Browser();
        reviewer.login(reviewerEmail, 204);
        assertThat(writer.get("/patients").get("total").asLong()).isEqualTo(2);
        assertThat(writer.get("/session").get("role").asString()).isEqualTo("DENTIST");
        writer.json("POST", path, Map.of("body", "  "), 400);
        writer.json("POST", path, Map.of("body", "Nota ficticia", "authorId", reviewerId), 201);
        writer.json("POST", "/clinical/patients/" + anotherPatient + "/notes", Map.of("body", "Entrada ficticia"), 201);
        var note = reviewer.get(path).get("notes").get(0);
        assertThat(note.get("body").asString()).isEqualTo("Nota ficticia");
        String authorName = admin.get("/dentists").valueStream()
                .filter(d -> d.get("id").asString().equals(writerId)).findFirst().orElseThrow().get("name").asString();
        assertThat(note.get("author").asString()).isEqualTo(authorName);
        assertThat(note.get("recordedAt").asString()).isNotBlank();
        assertThat(admin.send("GET", path, null, null, false).statusCode()).isEqualTo(403);
        String staffEmail = email();
        admin.json("POST", "/members", credentials(staffEmail), 201);
        Browser staff = new Browser();
        staff.login(staffEmail, 204);
        staff.json("POST", path, Map.of("body", "Denegado"), 403);
        assertThat(staff.send("GET", path, null, null, false).statusCode()).isEqualTo(403);
        assertThat(writer.send("GET", foreignPath, null, null, false).statusCode()).isEqualTo(404);
        writer.json("POST", foreignPath, Map.of("body", "Denegado"), 404);
        writer.json("POST", "/patients", Map.of("name", "Denegado"), 403);
        admin.json("PUT", "/dentists/" + writerId + "/inactive", Map.of(), 204);
        assertThat(writer.send("GET", path, null, null, false).statusCode()).isEqualTo(403);
        assertThat(writer.send("GET", "/patients", null, null, false).statusCode()).isEqualTo(403);
        writer.json("POST", path, Map.of("body", "Denegado"), 403);
        new Browser().login(email, 401);
        assertThat(reviewer.get(path).get("notes")).hasSize(1);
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
