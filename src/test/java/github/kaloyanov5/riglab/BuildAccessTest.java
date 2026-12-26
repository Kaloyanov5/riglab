package github.kaloyanov5.riglab;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import github.kaloyanov5.riglab.entity.Build;
import github.kaloyanov5.riglab.entity.Role;
import github.kaloyanov5.riglab.entity.User;
import github.kaloyanov5.riglab.repository.BuildRepository;
import github.kaloyanov5.riglab.repository.UserRepository;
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
