package com.hrms.studio;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.ResultSet;

/**
 * Startup migration that ensures the document template text columns are wide
 * enough to hold full letter bodies. Hibernate's {@code update} DDL mode does
 * not widen existing columns, so a pre-existing narrow {@code body_template}
 * column would cause {@code Data too long for column 'body_template'} when the
 * template seeder inserts long bodies. This runner widens it to LONGTEXT
 * (MySQL) without touching any data.
 */
@Component
@Order(org.springframework.core.Ordered.HIGHEST_PRECEDENCE + 50)
public class StudioSchemaMigration implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(StudioSchemaMigration.class);

    private static final String COLUMN_TYPE_SQL =
            "SELECT data_type FROM information_schema.columns " +
            "WHERE table_schema = DATABASE() AND table_name = ? AND column_name = ?";

    private final JdbcTemplate jdbc;

    public StudioSchemaMigration(DataSource dataSource) {
        this.jdbc = new JdbcTemplate(dataSource);
    }

    @Override
    public void run(org.springframework.boot.ApplicationArguments args) {
        widen("body_template");
        widen("header_text");
    }

    private void widen(String column) {
        String dataType = jdbc.queryForObject(
                COLUMN_TYPE_SQL, String.class, "studio_document_templates", column);
        if (dataType == null) {
            log.info("StudioSchemaMigration: column {}.{} not found; skipping.", "studio_document_templates", column);
            return;
        }
        if ("longtext".equalsIgnoreCase(dataType)) {
            return;
        }
        try {
            jdbc.execute("ALTER TABLE studio_document_templates MODIFY COLUMN " + column + " LONGTEXT NOT NULL");
            log.info("StudioSchemaMigration: widened {}.{} to LONGTEXT (was {}).", "studio_document_templates", column, dataType);
        } catch (Exception e) {
            log.warn("StudioSchemaMigration: could not widen {}.{} to LONGTEXT: {}", "studio_document_templates", column, e.getMessage());
        }
    }
}
