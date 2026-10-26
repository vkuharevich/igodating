package com.igodating.chat.service.config;

import com.igodating.chat.db.api.ChatRepository;
import com.igodating.chat.db.postgres.ChatPostgresRepository;
import com.igodating.commons.postgre_repostiry.QueryBuilderConfiguration;
import com.igodating.commons.postgre_repostiry.SchemaInitializer;
import kr.pe.kwonnam.freemarkerdynamicqlbuilder.FreemarkerDynamicQlBuilder;
import liquibase.integration.spring.SpringLiquibase;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import tools.jackson.databind.json.JsonMapper;

import javax.sql.DataSource;

@Configuration(proxyBeanMethods = false)
@Log4j2
public class JdbcConfig {

    private static final String CHANGELOG_PATH = "classpath:liquibase/db.changelog-master.xml";

    // Chat restrictions are read at startup, so queries must wait until the schema is in place.
    @Bean
    @DependsOn("springLiquibase")
    public NamedParameterJdbcTemplate namedParameterJdbcTemplate(DataSource primaryDataSource) {
        return new NamedParameterJdbcTemplate(primaryDataSource);
    }

    @Bean
    public FreemarkerDynamicQlBuilder freemarkerDynamicQlBuilder() {
        return QueryBuilderConfiguration.createFreemarkerDynamicQlBuilder();
    }

    @Bean
    public ChatRepository chatRepository(NamedParameterJdbcTemplate jdbcTemplate, FreemarkerDynamicQlBuilder freemarkerDynamicQlBuilder, JsonMapper objectMapper) {
        return new ChatPostgresRepository(jdbcTemplate, objectMapper, freemarkerDynamicQlBuilder);
    }

    @Bean
    public SpringLiquibase springLiquibase(DataSource dataSource, @Value("${spring.jpa.properties.hibernate.default_schema}") String schema) {
        SchemaInitializer.createIfMissing(dataSource, schema);
        final SpringLiquibase springLiquibase = new SpringLiquibase();
        springLiquibase.setChangeLog(CHANGELOG_PATH);
        springLiquibase.setDataSource(dataSource);
        springLiquibase.setDefaultSchema(schema);
        springLiquibase.setLiquibaseSchema(schema);
        return springLiquibase;
    }
}
