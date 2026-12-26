package github.kaloyanov5.riglab;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import github.kaloyanov5.riglab.entity.Build;
import github.kaloyanov5.riglab.entity.Role;
import github.kaloyanov5.riglab.entity.User;
import github.kaloyanov5.riglab.repository.BuildRepository;
import github.kaloyanov5.riglab.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class BuildAccessTest {

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired BuildRepository builds;

    private Long owned;
    private Long ownerless;

    @BeforeEach
    void setUp() {
        User owner = saveUser("access-owner", Role.USER);
        saveUser("access-other", Role.USER);
        saveUser("access-admin", Role.ADMIN);
        owned = saveBuild(owner);
        ownerless = saveBuild(null);
    }

    private User saveUser(String name, Role role) {
        User u = new User();
        u.setUsername(name);
        u.setPasswordHash("x");
        u.setRole(role);
        return users.save(u);
    }

    private Long saveBuild(User owner) {
        Build b = new Build();
        b.setName("Access test");
        b.setOwner(owner);
        return builds.save(b).getId();
    }

    @Test
    void onlyAdminsListAllBuilds() throws Exception {
        mvc.perform(get("/api/builds")).andExpect(status().isUnauthorized());
        mvc.perform(head("/api/builds")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/builds").with(user("access-owner"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/builds").with(user("access-admin").roles("ADMIN"))).andExpect(status().isOk());
    }

    @Test
    void aBuildIsVisibleToItsOwnerAndAdminsOnly() throws Exception {
        mvc.perform(get("/api/builds/" + owned)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/builds/" + owned).with(user("access-other"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/builds/" + owned).with(user("access-owner"))).andExpect(status().isOk());
        mvc.perform(get("/api/builds/" + owned).with(user("access-admin").roles("ADMIN"))).andExpect(status().isOk());
    }

    @Test
    void aBuildWithoutOwnerIsVisibleToAdminsOnly() throws Exception {
        mvc.perform(get("/api/builds/" + ownerless).with(user("access-owner"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/builds/" + ownerless).with(user("access-admin").roles("ADMIN"))).andExpect(status().isOk());
    }

    @Test
    void usersStillSeeTheirOwnList() throws Exception {
        mvc.perform(get("/api/builds/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/builds/me").with(user("access-owner")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    private String share(Long id, String username) throws Exception {
        String body = mvc.perform(post("/api/builds/" + id + "/share").with(csrf()).with(user(username)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.shareToken");
    }

    @Test
    void aSharedBuildIsPublicButDoesNotSayWhoseItIs() throws Exception {
        String token = share(owned, "access-owner");
        assertThat(token).matches("[0-9a-f]{32}");
        assertThat(share(owned, "access-owner")).isEqualTo(token);
        String page = mvc.perform(get("/api/shared/" + token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Access test"))
                .andExpect(jsonPath("$.id").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        assertThat(page).doesNotContain("access-owner", "owner", token);
        mvc.perform(get("/api/builds/me").with(user("access-owner"))).andExpect(jsonPath("$[0].shareToken").value(token));
        // The link opens only the read-only view
        mvc.perform(get("/api/builds/" + owned)).andExpect(status().isUnauthorized());
    }

    @Test
    void onlyTheOwnerCanShare() throws Exception {
        String url = "/api/builds/" + owned + "/share";
        mvc.perform(post(url).with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(post(url).with(user("access-owner"))).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CSRF_INVALID"));
        mvc.perform(post(url).with(csrf()).with(user("access-other"))).andExpect(status().isForbidden());
        mvc.perform(post(url).with(csrf()).with(user("access-admin").roles("ADMIN"))).andExpect(status().isForbidden());
        mvc.perform(post("/api/builds/" + ownerless + "/share").with(csrf()).with(user("access-owner"))).andExpect(status().isForbidden());
        mvc.perform(post("/api/builds/999999/share").with(csrf()).with(user("access-owner"))).andExpect(status().isNotFound());
        assertThat(builds.findById(owned).orElseThrow().getShareToken()).isNull();
    }

    @Test
    void aStoppedLinkNeverWorksAgain() throws Exception {
        String token = share(owned, "access-owner");
        String url = "/api/builds/" + owned + "/share";
        mvc.perform(delete(url).with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(delete(url).with(csrf()).with(user("access-other"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/shared/" + token)).andExpect(status().isOk());

        mvc.perform(delete(url).with(csrf()).with(user("access-owner"))).andExpect(status().isNoContent());
        mvc.perform(get("/api/shared/" + token)).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("LINK_NOT_FOUND"));
        assertThat(share(owned, "access-owner")).isNotEqualTo(token);
        mvc.perform(get("/api/shared/" + token)).andExpect(status().isNotFound());

        mvc.perform(delete(url).with(csrf()).with(user("access-admin").roles("ADMIN"))).andExpect(status().isNoContent());
        assertThat(builds.findById(owned).orElseThrow().getShareToken()).isNull();
    }

    @Test
    void madeUpAndDeletedLinksAreNotFound() throws Exception {
        for (String token : new String[]{"0".repeat(32), "null", "x".repeat(500)}) {
            mvc.perform(get("/api/shared/" + token)).andExpect(status().isNotFound());
        }
        String token = share(owned, "access-owner");
        mvc.perform(delete("/api/builds/" + owned).with(csrf()).with(user("access-owner"))).andExpect(status().isNoContent());
        mvc.perform(get("/api/shared/" + token)).andExpect(status().isNotFound());
    }

    @Test
    void compatibilityChecksStayPublic() throws Exception {
        mvc.perform(post("/api/builds/check-compatibility").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/builds/check-compatibility/batch").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"slot\":\"cpu\",\"current\":{},\"candidateIds\":[999999]}"))
                .andExpect(status().isOk());
    }

    @Test
    void savingNeedsLogin() throws Exception {
        mvc.perform(post("/api/builds").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }
}
