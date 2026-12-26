package github.kaloyanov5.riglab.recommendation;

import github.kaloyanov5.riglab.config.CatalogSeeder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RecommendationApiTest {

    @Autowired MockMvc mvc;
    @Autowired CatalogSeeder seeder;
    @Autowired RecommendationService service;

    @BeforeEach
    void load() {
        seeder.seedIfEmpty();
    }

    private ResultActions ask(String body) throws Exception {
        return mvc.perform(post("/api/recommendations").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void aVisitorGetsBuildsWithoutAnAccount() throws Exception {
        ask("{\"budget\":1500,\"use\":\"GAMING\",\"resolution\":\"QHD\",\"games\":[\"cs2\",\"cyberpunk-2077\"],\"target\":144}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.builds.length()").value(3))
                .andExpect(jsonPath("$.builds[0].kinds[0]").value("BEST_VALUE"))
                .andExpect(jsonPath("$.builds[0].parts.ramIds.length()").value(2))
                .andExpect(jsonPath("$.builds[0].games.length()").value(2))
                .andExpect(jsonPath("$.builds[0].reasons[0].code").value("REASON_VALUE"));
    }

    @Test
    void onlyBudgetAndUseAreNeeded() throws Exception {
        ask("{\"budget\":300,\"use\":\"OFFICE\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.builds").isEmpty())
                .andExpect(jsonPath("$.minimum").isNumber());
    }

    @Test
    void badInputIsRefused() throws Exception {
        for (String body : new String[]{"{}", "{\"budget\":1500}", "{\"budget\":99,\"use\":\"GAMING\"}",
                "{\"budget\":20001,\"use\":\"GAMING\"}", "{\"budget\":1500,\"use\":\"MINING\"}",
                "{\"budget\":1500,\"use\":\"GAMING\",\"target\":999}", "{\"budget\":1500,\"use\":\"GAMING\",\"games\":[\"tetris\"]}",
                "{\"budget\":1500,\"use\":\"GAMING\",\"games\":[null]}",
                "{\"budget\":1500,\"use\":\"GAMING\",\"games\":[\"cs2\",\"cs2\",\"cs2\",\"cs2\",\"cs2\",\"cs2\"]}"}) {
            ask(body).andExpect(status().isBadRequest());
        }
        mvc.perform(post("/api/recommendations").contentType(MediaType.APPLICATION_JSON).content("{\"budget\":1500,\"use\":\"GAMING\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void examplesAreNotWorkedOutForEveryVisitor() {
        assertThat(service.examples()).isSameAs(service.examples());
    }

    @Test
    void examplesAndGamesArePublic() throws Exception {
        mvc.perform(get("/api/recommendations/examples")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].build.price").isNumber());
        mvc.perform(get("/api/games")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(20))
                .andExpect(jsonPath("$[0].name").value("Counter-Strike 2"));
    }
}
