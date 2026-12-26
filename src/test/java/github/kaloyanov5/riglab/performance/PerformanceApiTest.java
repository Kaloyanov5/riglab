package github.kaloyanov5.riglab.performance;

import github.kaloyanov5.riglab.entity.Component;
import github.kaloyanov5.riglab.entity.ComponentType;
import github.kaloyanov5.riglab.entity.component_details.CpuDetails;
import github.kaloyanov5.riglab.entity.component_details.GpuDetails;
import github.kaloyanov5.riglab.repository.ComponentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PerformanceApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private ComponentRepository components;

    @Test
    void anyoneCanAskForAnEstimate() throws Exception {
        mvc.perform(get("/api/performance?cpuId={c}&gpuId={g}", cpu(807), gpu(36676)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.games.length()").value(20))
                .andExpect(jsonPath("$.games[0].estimates.FHD.fps").isNumber())
                .andExpect(jsonPath("$.overall.FHD").value("CPU"));
        mvc.perform(get("/api/performance?cpuId={c}&gpuId={g}", cpu(1385), gpu(8263)))
                .andExpect(jsonPath("$.overall.UHD").value("GPU"));
    }

    @Test
    void aPartWithoutAScoreGivesNoEstimates() throws Exception {
        mvc.perform(get("/api/performance?cpuId={c}&gpuId={g}", cpu(null), gpu(10_000)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.games").isEmpty());
    }

    @Test
    void wrongPartsAreRefused() throws Exception {
        long cpu = cpu(1000);
        mvc.perform(get("/api/performance?cpuId={c}&gpuId={c}", cpu, cpu)).andExpect(status().isNotFound());
        mvc.perform(get("/api/performance?cpuId={c}&gpuId=999999", cpu)).andExpect(status().isNotFound());
        mvc.perform(get("/api/performance?cpuId=abc&gpuId=1")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/performance")).andExpect(status().isBadRequest());
    }

    private long cpu(Integer score) {
        Component part = part(ComponentType.CPU);
        CpuDetails details = new CpuDetails();
        details.setComponent(part);
        details.setSocket("AM5");
        details.setGamingScore(score);
        part.setCpuDetails(details);
        return components.saveAndFlush(part).getId();
    }

    private long gpu(Integer score) {
        Component part = part(ComponentType.GPU);
        GpuDetails details = new GpuDetails();
        details.setComponent(part);
        details.setPerformanceScore(score);
        part.setGpuDetails(details);
        return components.saveAndFlush(part).getId();
    }

    private static Component part(ComponentType type) {
        Component part = new Component();
        part.setName("Test " + type);
        part.setBrand("Test");
        part.setType(type);
        return part;
    }
}
