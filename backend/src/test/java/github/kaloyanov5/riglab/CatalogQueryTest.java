package github.kaloyanov5.riglab;

import github.kaloyanov5.riglab.entity.Component;
import github.kaloyanov5.riglab.entity.ComponentType;
import github.kaloyanov5.riglab.entity.component_details.CpuDetails;
import github.kaloyanov5.riglab.repository.ComponentRepository;
import github.kaloyanov5.riglab.service.ComponentService;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CatalogQueryTest {

    @Autowired private ComponentService service;
    @Autowired private ComponentRepository components;
    @Autowired private EntityManager entityManager;

    @Test
    void theWholeCatalogIsLoadedWithOneQuery() {
        for (int i = 0; i < 5; i++) {
            Component cpu = new Component();
            cpu.setName("Query CPU " + i);
            cpu.setBrand("AMD");
            cpu.setType(ComponentType.CPU);
            CpuDetails details = new CpuDetails();
            details.setComponent(cpu);
            details.setSocket("AM5");
            cpu.setCpuDetails(details);
            components.save(cpu);
        }
        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        assertThat(service.getAllComponents()).hasSizeGreaterThanOrEqualTo(5);

        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
        statistics.setStatisticsEnabled(false);
    }
}
