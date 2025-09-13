package com.example.spring_batch_file_parsing.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import javax.sql.DataSource;

@Configuration
public class H2SqlScriptLoader {

    private static final Logger log = LoggerFactory.getLogger(H2SqlScriptLoader.class);
    private final DataSource dataSource;

    @Value("classpath:spring_batch_h2_schema.sql") // Make sure this file exists in src/main/resources/sql
    private Resource sqlScript;

    public H2SqlScriptLoader(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @PostConstruct
    public void loadScriptIntoH2() {
        log.info("Loading Script into H2 >> Start");
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator(sqlScript);
        populator.execute(dataSource);
        log.info("Loading Script into H2 >> End");
    }


}
