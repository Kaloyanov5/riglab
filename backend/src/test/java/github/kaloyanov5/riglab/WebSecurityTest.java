package github.kaloyanov5.riglab;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class WebSecurityTest {

    @Autowired MockMvc mvc;

    private static final String ACCOUNT = "{\"username\":\"%s\",\"password\":\"%s\"}";

    @Test
    void changesWithoutTheCsrfTokenAreRefused() throws Exception {
        for (String url : new String[]{"/api/auth/login", "/api/auth/register", "/api/builds", "/api/components"}) {
            mvc.perform(post(url).with(user("someone").roles("ADMIN")).contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CSRF_INVALID"));
        }
    }

    private void refuse(String url, String body, int status, String code) throws Exception {
        mvc.perform(post(url).with(csrf()).with(r -> { r.setRemoteAddr("10.0.0.9"); return r; })
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is(status)).andExpect(jsonPath("$.code").value(code));
    }

    @Test
    void accountMistakesHaveCodes() throws Exception {
        refuse("/api/auth/login", ACCOUNT.formatted("nobody", "secret1"), 401, "BAD_CREDENTIALS");
        refuse("/api/auth/login", "not json", 400, "INVALID_REQUEST");
        refuse("/api/auth/register", ACCOUNT.formatted("cyr", "я".repeat(40)), 400, "PASSWORD_TOO_LONG");
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(ACCOUNT.formatted("a b", "123")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.username.code").value("FIELD_USERNAME"))
                .andExpect(jsonPath("$.fields.password.code").value("FIELD_SIZE"))
                .andExpect(jsonPath("$.fields.password.params.min").value(6));
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(ACCOUNT.formatted("", "secret1")))
                .andExpect(jsonPath("$.fields.username.code").value("FIELD_REQUIRED"));
    }

    @Test
    void adminRulesAreEnforcedByTheApi() throws Exception {
        String part = "{\"name\":\"X\",\"brand\":\"B\",\"type\":\"CPU\"}";
        mvc.perform(post("/api/components").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(part))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/components").with(csrf()).with(user("u")).contentType(MediaType.APPLICATION_JSON).content(part))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(put("/api/components/1").with(csrf()).with(user("u")).contentType(MediaType.APPLICATION_JSON).content(part))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/components/1").with(csrf()).with(user("u"))).andExpect(status().isForbidden());
    }

    @Test
    void oversizedInputIsRefused() throws Exception {
        refuse("/api/builds/check-compatibility", "{\"ramIds\":[1,1,1,1,1]}", 400, "INVALID_FIELDS");
        refuse("/api/builds/check-compatibility/batch", "{\"slot\":\"cpu\",\"current\":{},\"candidateIds\":["
                + "1,".repeat(500) + "1]}", 400, "INVALID_FIELDS");
        mvc.perform(get("/api/components/paged?size=100000")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/components/paged?sortBy=passwordHash")).andExpect(status().isBadRequest());
    }

    @Test
    void pagesGoToTheReactAppButTheApiDoesNot() throws Exception {
        for (String page : new String[]{"/", "/catalog", "/catalog/7", "/login", "/builds", "/admin", "/results", "/shared/abc"}) {
            mvc.perform(get(page)).andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
        }
        mvc.perform(get("/no/such/page").accept(MediaType.TEXT_HTML))
                .andExpect(status().isNotFound()).andExpect(forwardedUrl("/index.html"));
        mvc.perform(get("/api/no-such").accept(MediaType.TEXT_HTML))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(get("/api/components/999999"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("COMPONENT_NOT_FOUND"));
        mvc.perform(get("/api-docs")).andExpect(status().isOk());
    }
}
