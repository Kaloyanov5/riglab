package github.kaloyanov5.riglab;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@WithMockUser(roles = "ADMIN")
class ComponentDetailsTest {

    @Autowired MockMvc mvc;

    private String create(String json) throws Exception {
        String body = mvc.perform(post("/api/components").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return "/api/components/" + JsonPath.read(body, "$.id");
    }

    @Test
    void cpuScoresAndGraphicsAreStoredAndUpdated() throws Exception {
        String url = create("""
                {"name":"X","brand":"B","type":"CPU","cpuSocket":"AM5",
                 "cpuGamingScore":90,"cpuMultiCoreScore":15000,"cpuIntegratedGraphics":false}""");
        mvc.perform(get(url))
                .andExpect(jsonPath("$.details.gamingScore").value(90))
                .andExpect(jsonPath("$.details.multiCoreScore").value(15000))
                .andExpect(jsonPath("$.details.integratedGraphics").value(false));

        mvc.perform(put(url).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"X","brand":"B","type":"CPU","cpuSocket":"AM5",
                 "cpuGamingScore":95,"cpuMultiCoreScore":16000,"cpuIntegratedGraphics":true}"""))
                .andExpect(status().isOk());
        mvc.perform(get(url))
                .andExpect(jsonPath("$.details.gamingScore").value(95))
                .andExpect(jsonPath("$.details.multiCoreScore").value(16000))
                .andExpect(jsonPath("$.details.integratedGraphics").value(true));
    }

    @Test
    void aPartWithoutPhotoShowsTheIllustrationOfItsCurrentType() throws Exception {
        String url = create("""
                {"name":"X","brand":"B","type":"CPU","imageUrl":"/images/categories/cpu.svg"}""");
        mvc.perform(get(url)).andExpect(jsonPath("$.imageUrl").value("/images/categories/cpu.svg"));

        mvc.perform(put(url).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"X","brand":"B","type":"GPU","imageUrl":"/images/categories/cpu.svg"}"""))
                .andExpect(status().isOk());
        mvc.perform(get(url)).andExpect(jsonPath("$.imageUrl").value("/images/categories/gpu.svg"));

        mvc.perform(put(url).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"X","brand":"B","type":"GPU","imageUrl":"/images/components/x.jpg"}"""))
                .andExpect(status().isOk());
        mvc.perform(get(url)).andExpect(jsonPath("$.imageUrl").value("/images/components/x.jpg"));
    }

    @Test
    void coolerAndCaseHeightsAreStored() throws Exception {
        String cooler = create("""
                {"name":"X","brand":"B","type":"COOLER","coolerType":"Air","coolerHeightMm":158}""");
        mvc.perform(get(cooler)).andExpect(jsonPath("$.details.heightMm").value(158));

        String pcCase = create("""
                {"name":"X","brand":"B","type":"CASE","caseSupportedFormFactor":"ATX","caseMaxCoolerHeightMm":170}""");
        mvc.perform(get(pcCase)).andExpect(jsonPath("$.details.maxCoolerHeightMm").value(170));
    }
}
