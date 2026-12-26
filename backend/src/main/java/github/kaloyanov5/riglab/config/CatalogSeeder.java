package github.kaloyanov5.riglab.config;

import github.kaloyanov5.riglab.repository.ComponentRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.datasource.init.DatabasePopulatorUtils;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;

/**
 * Fills the catalog on first start. An existing catalog is never touched, so admin edits and deletions stay.
 * Everything runs in one transaction: a broken script stops startup and leaves no half-filled catalog.
 */
@Component
public class CatalogSeeder implements ApplicationRunner {

    private final ComponentRepository components;
    private final DataSource dataSource;
    private final TransactionTemplate transaction;
    private final Resource script;

    public CatalogSeeder(ComponentRepository components, DataSource dataSource,
                         PlatformTransactionManager transactionManager,
                         @Value("classpath:seed/catalog.sql") Resource script) {
        this.components = components;
        this.dataSource = dataSource;
        this.transaction = new TransactionTemplate(transactionManager);
        this.script = script;
    }

    @Override
    public void run(ApplicationArguments args) {
        seedIfEmpty();
    }

    public boolean seedIfEmpty() {
        return Boolean.TRUE.equals(transaction.execute(status -> {
            if (components.count() > 0) return false;
            ResourceDatabasePopulator populator = new ResourceDatabasePopulator(script);
            populator.setSqlScriptEncoding("UTF-8");
            DatabasePopulatorUtils.execute(populator, dataSource);
            return true;
        }));
    }
}
