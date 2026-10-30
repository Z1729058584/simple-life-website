package com.example.memoryassistant.controller;

import com.fasterxml.jackson.databind.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.env.Environment;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.*;
import static org.junit.jupiter.api.Assertions.*;

/** Real startup/config/HTTP regression: never override the screening property. */
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT, properties={
    "server.address=127.0.0.1", "spring.jpa.hibernate.ddl-auto=create-drop",
    "app.commerce.enabled=false", "app.deepseek-api-key=", "app.alipay.merchant-private-key=", "app.alipay.public-key="})
@DirtiesContext(classMode=DirtiesContext.ClassMode.AFTER_CLASS)
class DefaultMemoryScreeningHttpTest {
    static final Path TEMP;
    static { try { TEMP=Files.createTempDirectory("default-screening-http-"); TEMP.toFile().deleteOnExit();
        for(String f:List.of("test.db","test.db-wal","test.db-shm")) TEMP.resolve(f).toFile().deleteOnExit();
    } catch(Exception e) { throw new ExceptionInInitializerError(e); } }
    @DynamicPropertySource static void config(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url",()->"jdbc:sqlite:"+TEMP.resolve("test.db"));
        r.add("app.jwt-secret",()->"synthetic-default-screening-"+TEMP.getFileName());
    }
    @LocalServerPort int port;
    @Autowired ObjectMapper json;
    @Autowired Environment environment;
    final HttpClient http=HttpClient.newHttpClient();
    HttpResponse<String> call(String method,String path,String jwt,String device,Object data)throws Exception {
        var b=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path)).header("Content-Type","application/json");
        if(jwt!=null)b.header("Authorization","Bearer "+jwt);
        if(device!=null)b.header("X-Pet-Device-Token",device);
        return http.send(b.method(method,data==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(json.writeValueAsString(data))).build(),HttpResponse.BodyHandlers.ofString());
    }
    JsonNode ok(HttpResponse<String> r)throws Exception { assertEquals(200,r.statusCode(),r.body());return json.readTree(r.body()); }
    Map<String,Object> entry(String id,String title,String text) { return Map.of("id",id,"title",title,"text",text,"photo","","shared",false); }
    Map<String,Object> home(List<Map<String,Object>> entries) {return Map.of("name","小强","personality","","likes","","published",false,"entries",entries);}
    @Test void defaultResourceDecodesAllTermsWithoutCustomConfiguration() {
        assertNull(environment.getProperty("APP_MEMORY_BLOCKED_TERMS"),"Run in a clean environment without custom dictionary");
        assertEquals("出售枪支,贩卖毒品,裸聊招嫖,色情直播,代开发票",environment.getProperty("app.memory-screening.blocked-terms"));
    }
    @Test void defaultTermsProtectBrowserAndPairedDesktopCreatesAndEdits()throws Exception {
        String jwt=ok(call("POST","/api/auth/register",null,null,Map.of("email",UUID.randomUUID()+"@example.invalid","password","synthetic-default-only"))).get("token").asText();
        ok(call("POST","/api/pets/claim",jwt,null,null));
        String code=ok(call("POST","/api/pets/device-pairing",jwt,null,Map.of("scopes",List.of("pet-home")))).get("code").asText();
        String device=ok(call("POST","/api/desktop/pair",null,null,Map.of("code",code,"deviceName","synthetic default screening"))).get("token").asText();
        ok(call("PUT","/api/pet-home",jwt,null,Map.of("home",home(List.of(entry("one","普通标题","普通日常"))))));
        JsonNode before=ok(call("GET","/api/pet-home",jwt,null,null));
        for(String path:List.of("/api/pet-home","/api/desktop/pet-home")) {
            for(String id:List.of("one","new-entry")) {
                for(String field:List.of("title","text")) {
                    for(String term:List.of("出售枪支","贩卖毒品","裸聊招嫖","色情直播","代开发票")) {
                        var blocked=new HashMap<String,Object>(entry(id,"普通标题","普通正文"));blocked.put(field,term);
                        var entries=new ArrayList<Map<String,Object>>();
                        if(id.equals("new-entry"))entries.add(entry("one","普通标题","普通日常"));
                        entries.add(blocked);
                        var result=call("PUT",path,path.contains("desktop")?null:jwt,path.contains("desktop")?device:null,
                            Map.of("version",before.get("version").asLong(),"home",home(entries)));
                        assertEquals(400,result.statusCode(),path+" "+id+" "+field);
                        assertFalse(result.body().contains(term));
                        assertEquals(before,ok(call("GET","/api/pet-home",jwt,null,null)));
                        assertEquals(before,ok(call("GET","/api/desktop/pet-home",null,device,null)));
                    }
                }
            }
        }
        assertEquals(403,call("GET","/api/public/pet-homes/"+before.get("publicId").asText(),null,null,null).statusCode());
    }
}
