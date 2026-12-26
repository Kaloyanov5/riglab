package github.kaloyanov5.riglab;

import github.kaloyanov5.riglab.config.CatalogSeeder;
import github.kaloyanov5.riglab.repository.ComponentRepository;
import github.kaloyanov5.riglab.service.ComponentService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class CatalogSeederTest {

    @Autowired CatalogSeeder seeder;
    @Autowired ComponentRepository components;
    @Autowired ComponentService componentService;
    @Autowired DataSource dataSource;
    @Autowired PlatformTransactionManager transactionManager;

    /** The in-memory database is shared with other tests, so leave a full catalog behind. */
    @AfterEach
    void restoreCatalog() {
        components.deleteAll();
        seeder.seedIfEmpty();
    }

    @Test
    void startupFillsAnEmptyCatalogOnlyOnce() {
        long count = components.count();
        assertThat(count).isPositive();
        assertThat(seeder.seedIfEmpty()).isFalse();
        assertThat(components.count()).isEqualTo(count);
    }

    @Test
    void aDeletedPartStaysDeleted() {
        componentService.deleteComponent(1L);
        seeder.seedIfEmpty();
        assertThat(components.existsById(1L)).isFalse();
    }

    @Test
    void aBrokenScriptFailsAndLeavesNothingBehind() {
        components.deleteAll();
        var broken = new ByteArrayResource("""
                INSERT INTO components (id, name, brand, type, price) VALUES (900, 'X', 'B', 'CPU', 1);
                INSERT INTO no_such_table (id) VALUES (1);
                """.getBytes());
        var brokenSeeder = new CatalogSeeder(components, dataSource, transactionManager, broken);
        assertThatThrownBy(brokenSeeder::seedIfEmpty).isInstanceOf(RuntimeException.class);
        assertThat(components.count()).isZero();
    }
}
