package com.igodating.commons.postgre_repostiry;

import lombok.experimental.UtilityClass;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.util.regex.Pattern;

/**
 * A database volume created before a service existed lacks its schema; Liquibase can't run until it is there.
 */
@UtilityClass
public class SchemaInitializer {

    private static final Pattern SCHEMA_NAME = Pattern.compile("[a-z_][a-z0-9_]*");

    public void createIfMissing(DataSource dataSource, String schema) {
        if (!SCHEMA_NAME.matcher(schema).matches()) {
            throw new IllegalArgumentException("Unexpected schema name: " + schema);
        }
        new JdbcTemplate(dataSource).execute("create schema if not exists " + schema);
    }
}
