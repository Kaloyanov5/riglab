package github.kaloyanov5.riglab;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Uses real CSRF cookies. The other tests' csrf() helper replaces the token store of their shared
 * application, so this one starts its own, with its own database.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:login-flow;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class LoginFlowTest {

    @Autowired MockMvc mvc;

    @Test
    void registeringWithTheCookieTokenLogsInAndChangesTheSession() throws Exception {
        Cookie token = mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_REQUIRED"))
                .andReturn().getResponse().getCookie("XSRF-TOKEN");
        assertThat(token).isNotNull();
        assertThat(token.isHttpOnly()).isFalse();

        MockHttpSession session = new MockHttpSession();
        String before = session.getId();
        mvc.perform(post("/api/auth/register").session(session).cookie(token).header("X-XSRF-TOKEN", token.getValue())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"username\":\"web-user\",\"password\":\"secret1\"}"))
                .andExpect(status().isCreated());
        assertThat(session.getId()).isNotEqualTo(before);
        MvcResult me = mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk()).andReturn();
        assertThat((String) JsonPath.read(me.getResponse().getContentAsString(), "$.role")).isEqualTo("USER");
        assertThat(me.getResponse().getCookie("XSRF-TOKEN")).isNotNull();
    }
}
