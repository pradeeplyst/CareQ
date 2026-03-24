package com.careq.sso.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.AbstractDependsOnBeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.datasource.init.DataSourceInitializer;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.core.io.ClassPathResource;
import javax.sql.DataSource;
import liquibase.integration.spring.SpringLiquibase;

@Configuration
public class DatabaseInitializerConfig {

    @Bean
    public DataSourceInitializer dataSourceInitializer(DataSource dataSource) {
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
        populator.addScript(new ClassPathResource("schema.sql"));
        populator.setContinueOnError(true);

        DataSourceInitializer initializer = new DataSourceInitializer();
        if (dataSource != null) {
            initializer.setDataSource(dataSource);
        }
        initializer.setDatabasePopulator(populator);
        return initializer;
    }

    /**
     * This ensures that the 'liquibase' bean depends on 'dataSourceInitializer',
     * forcing the schema creation to run first.
     */
    @Configuration
    public static class LiquibaseDependencyConfiguration extends AbstractDependsOnBeanFactoryPostProcessor {
        public LiquibaseDependencyConfiguration() {
            super(SpringLiquibase.class, DataSourceInitializer.class);
        }
    }
}
