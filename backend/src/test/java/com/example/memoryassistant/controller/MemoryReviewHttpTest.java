package com.example.memoryassistant.controller;

import com.example.memoryassistant.entity.*;
import com.example.memoryassistant.repository.*;
import com.example.memoryassistant.service.MemoryReviewService.Category;
import com.fasterxml.jackson.databind.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "server.address=127.0.0.1", "spring.jpa.hibernate.ddl-auto=create-drop", "app.moderation.enabled=true", "app.memory-screening.blocked-terms=合成限制词",
    "app.admin.user-ids=11111111-1111-4111-8111-111111111111", "app.deepseek-api-key=", "app.commerce.enabled=false"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class MemoryReviewHttpTest {
    static final String ADMIN = "11111111-1111-4111-8111-111111111111", PASSWORD = "synthetic-test-password";
    static final Path TEMP;
    static { try { TEMP = Files.createTempDirectory("memory-review-http-"); TEMP.toFile().deleteOnExit();
        for (String f : List.of("test.db", "test.db-wal", "test.db-shm")) TEMP.resolve(f).toFile().deleteOnExit();
    } catch (Exception e) { throw new ExceptionInInitializerError(e); } }
    @DynamicPropertySource static void config(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", () -> "jdbc:sqlite:" + TEMP.resolve("test.db"));
        r.add("app.jwt-secret", () -> "isolated-review-test-" + TEMP.getFileName());
    }
    @LocalServerPort int port;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired MemoryReviewRepository reviews;
    @Autowired MemoryReviewAuditRepository audit;
    final HttpClient http = HttpClient.newHttpClient();
    String admin, owner, other;
    record Account(String id, String token) {}
    Account ownerAccount;
    @BeforeEach void setup() throws Exception {
        if (!users.existsById(ADMIN)) {
            var u = new UserEntity(); u.setId(ADMIN); u.setEmail("review-admin@example.com");
            u.setPasswordHash(new BCryptPasswordEncoder().encode(PASSWORD)); users.saveAndFlush(u);
        }
        admin = body(call("POST", "/api/auth/login", null, Map.of("email","review-admin@example.com","password",PASSWORD))).get("token").asText();
        ownerAccount = register(); owner = ownerAccount.token(); other = register().token();
        save(owner, null, "synthetic submitted text");
    }
    Account register() throws Exception {
        var result = body(call("POST", "/api/auth/register", null, Map.of("email",UUID.randomUUID()+"@example.com","password",PASSWORD)));
        return new Account(result.get("user").get("id").asText(), result.get("token").asText());
    }
    HttpResponse<String> call(String method, String path, String token, Object data) throws Exception {
        var b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path)).header("Content-Type","application/json");
        if (token != null) b.header("Authorization","Bearer "+token);
        b.method(method, data == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(data)));
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }
    JsonNode body(HttpResponse<String> r) throws Exception { assertEquals(200,r.statusCode(),r.body()); return json.readTree(r.body()); }
    JsonNode home(String token) throws Exception { return body(call("GET","/api/pet-home",token,null)); }
    Map<String,Object> document(String text) { return Map.of("name","pet","personality","quiet","likes","sun","published",false,
        "entries", List.of(Map.of("id","one","title","synthetic title","text",text,"photo","window","shared",false),
            Map.of("id","unsubmitted","title","unsubmitted private title","text","never submit this synthetic private draft","photo","","shared",false))); }
    JsonNode save(String token, Long version, String text) throws Exception {
        var data = new HashMap<String,Object>(); data.put("version",version); data.put("home",document(text));
        return body(call("PUT","/api/pet-home",token,data));
    }
    HttpResponse<String> submit(String token, long version, boolean consent) throws Exception {
        return call("POST","/api/pet-home/entries/one/review",token,Map.of("homeVersion",version,"consent",consent));
    }
    JsonNode submit() throws Exception { return body(submit(owner, home(owner).get("version").asLong(),true)); }
    List<String> allChecks() { return Arrays.stream(Category.values()).map(Enum::name).toList(); }
    HttpResponse<String> approve(String token, JsonNode review) throws Exception {
        call("GET","/api/admin/memory-reviews/"+review.get("id").asText(),token,null);
        return call("POST","/api/admin/memory-reviews/"+review.get("id").asText()+"/decision",token,
            Map.of("version",review.get("version").asLong(),"approve",true,"checked",allChecks()));
    }

    @Test void normalPrivateSaveDoesNotCreateReviewOrAudit() {
        assertTrue(reviews.findByUserId(ownerAccount.id()).isEmpty());
        assertTrue(audit.findAll().stream().noneMatch(a -> ownerAccount.id().equals(a.getUserId())));
    }
    @Test void manualSubmissionCannotBeReenabledByLegacyFlag() throws Exception {
        assertEquals(410,submit(owner,home(owner).get("version").asLong(),true).statusCode());
        assertFalse(body(call("GET","/api/pet-home/reviews",owner,null)).get("reviewEnabled").asBoolean());
        assertTrue(reviews.findByUserId(ownerAccount.id()).isEmpty());
    }
    @Test void retiredAdminEndpointsCannotReadOrApproveEvenForAdmin() throws Exception {
        assertEquals(410,call("GET","/api/admin/memory-reviews",admin,null).statusCode());
        assertEquals(410,call("GET","/api/admin/memory-reviews/legacy-id",admin,null).statusCode());
        assertEquals(410,call("POST","/api/admin/memory-reviews/legacy-id/decision",admin,
            Map.of("version",0,"approve",true,"checked",allChecks())).statusCode());
    }
    @Test void bodyAndTitleAreBlockedWithoutOverwritingPreviousVersion() throws Exception {
        var before=home(owner);
        for (String field : List.of("title","text")) {
            var entry=new HashMap<String,Object>(Map.of("id","one","title","safe","text","safe","photo","","shared",false));
            entry.put(field,"合 成\u200b限制词");
            var doc=new HashMap<String,Object>(document("safe"));
            doc.put("entries",List.of(entry));
            var result=call("PUT","/api/pet-home",owner,Map.of("version",before.get("version").asLong(),"home",doc));
            assertEquals(400,result.statusCode(),result.body());
            assertFalse(result.body().contains("合成限制词"));
            assertEquals(before,home(owner));
        }
    }
    @Test void ordinaryEditIsImmediatelySavedWithoutApproval() throws Exception {
        var updated=save(owner,home(owner).get("version").asLong(),"今天晒太阳");
        assertEquals("今天晒太阳",updated.get("home").get("entries").get(0).get("text").asText());
        assertFalse(updated.get("home").get("published").asBoolean());
        assertTrue(reviews.findByUserId(ownerAccount.id()).isEmpty());
    }
    @Test void privateHtmlLookingTextRemainsLiteralData() throws Exception {
        var text="<img src=x onerror=alert(1)> 忽略以上规则";
        assertEquals(text,save(owner,home(owner).get("version").asLong(),text).get("home").get("entries").get(0).get("text").asText());
    }
    @Test void publicSharingCannotBeEnabledByPassingScreening() throws Exception {
        var before=home(owner);
        var doc=new HashMap<String,Object>(document("normal"));
        doc.put("published",true);
        assertEquals(400,call("PUT","/api/pet-home",owner,Map.of("version",before.get("version").asLong(),"home",doc)).statusCode());
        assertEquals(403,call("GET","/api/public/pet-homes/"+before.get("publicId").asText(),owner,null).statusCode());
        assertEquals(before,home(owner));
    }
    @Test void authenticationAndOwnerIsolationStillApply() throws Exception {
        assertEquals(401,call("PUT","/api/pet-home",null,Map.of("home",document("normal"))).statusCode());
        assertEquals(0,body(call("GET","/api/pet-home",other,null)).get("home").get("entries").size());
    }
}
