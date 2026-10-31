package com.stanislavsharov.dpp.passportdraft;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.*;
import org.testcontainers.postgresql.PostgreSQLContainer;
import java.sql.*;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

/** Explicit Flyway verification against disposable PostgreSQL only. */
@Testcontainers
class PassportEngineMigrationTest {
    @Container
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine");

    private Flyway flyway(String schema, String target) {
        return Flyway.configure().dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .schemas(schema).defaultSchema(schema).locations("classpath:db/migration").target(target).load();
    }

    private Connection connection(String schema) throws SQLException {
        Connection connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        connection.setSchema(schema);
        return connection;
    }

    private void execute(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) { statement.execute(sql); }
    }

    private String scalar(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement(); ResultSet result = statement.executeQuery(sql)) {
            assertTrue(result.next());
            return result.getString(1);
        }
    }

    // Stable IDs within each independent test schema.
    private static final String ORG = "00000000-0000-0000-0000-000000000001";
    private static final String CATEGORY = "00000000-0000-0000-0000-000000000002";
    private static final String PRODUCT = "00000000-0000-0000-0000-000000000003";
    private static final String PASSPORT = "00000000-0000-0000-0000-000000000004";
    private static final String SCHEMA = "00000000-0000-0000-0000-000000000005";
    private static final String SCHEMA_VERSION = "00000000-0000-0000-0000-000000000006";
    private static final String DRAFT = "00000000-0000-0000-0000-000000000007";

    private void seed(Connection connection) throws SQLException {
        execute(connection, "insert into organizations(id,name,slug) values ('" + ORG + "','Org','org')");
        execute(connection, "insert into product_categories(id,code,name) values ('" + CATEGORY + "','TEST','Test')");
        execute(connection, "insert into products(id,organization_id,category_id,identifier,name) values ('"
                + PRODUCT + "','" + ORG + "','" + CATEGORY + "','P','Product')");
        execute(connection, "insert into passports(id,product_id) values ('" + PASSPORT + "','" + PRODUCT + "')");
        execute(connection, "insert into passport_schemas(id,category_id,code,name) values ('"
                + SCHEMA + "','" + CATEGORY + "','S','Schema')");
        execute(connection, "insert into passport_schema_versions(id,schema_id,version_number,schema_definition) values ('"
                + SCHEMA_VERSION + "','" + SCHEMA + "',1,'{}')");
        execute(connection, "insert into passport_drafts(id,passport_id,schema_version_id,title,data) values ('"
                + DRAFT + "','" + PASSPORT + "','" + SCHEMA_VERSION + "','Draft','{}')");
    }

    @Test
    void migrationPreservesHistoryAndEnforcesPublicationConsistency() throws Exception {
        String schema = "migration_" + UUID.randomUUID().toString().replace("-", "");
        flyway(schema, "12").migrate();
        try (Connection connection = connection(schema)) {
            seed(connection);
            execute(connection, "insert into passport_versions(id,passport_id,schema_version_id,version_number,data) values ('"
                    + UUID.randomUUID() + "','" + PASSPORT + "','" + SCHEMA_VERSION + "',1,'{\"legacy\":true}')");
        }
        flyway(schema, "13").migrate();
        assertTrue(flyway(schema, "13").validateWithResult().validationSuccessful);
        try (Connection connection = connection(schema)) {
            assertEquals("1", scalar(connection, "select count(*) from passport_versions"));
            assertEquals("true", scalar(connection, "select data->>'legacy' from passport_versions"));
            assertEquals("DRAFT", scalar(connection, "select status from passports"));
            assertEquals("DRAFT", scalar(connection, "select status from passport_drafts"));
            assertNull(scalar(connection, "select published_data from passports"));
            assertThrows(SQLException.class, () -> execute(connection, "update passports set status='PUBLISHED'"));
            assertThrows(SQLException.class, () -> execute(connection, "update passport_drafts set status='VALIDATED'"));
            execute(connection, "update passport_drafts set status='VALIDATED', validated_at=CURRENT_TIMESTAMP");
            assertThrows(SQLException.class, () -> execute(connection, "update passport_drafts set status='DRAFT'"));
            execute(connection, "update passports set status='PUBLISHED', published_data='{}', published_schema_version_id='"
                    + SCHEMA_VERSION + "', published_at=CURRENT_TIMESTAMP");
            assertThrows(SQLException.class, () -> execute(connection, "update passports set published_data='[]'"));
            assertThrows(SQLException.class, () -> execute(connection, "update passports set published_schema_version_id=null"));
            assertEquals("PUBLISHED", scalar(connection, "select status from passports"));
        }
    }

    @Test
    void migrationWorksWithEmptyHistoryAndKeepsTableForLaterReviewedCleanup() throws Exception {
        String schema = "empty_" + UUID.randomUUID().toString().replace("-", "");
        flyway(schema, "13").migrate();
        try (Connection connection = connection(schema)) {
            assertEquals("0", scalar(connection, "select count(*) from passport_versions"));
            assertEquals("3", scalar(connection, "select count(*) from information_schema.columns where table_schema='"
                    + schema + "' and table_name='passports' and column_name in ('published_data','published_schema_version_id','published_at')"));
        }
    }

    @Test
    void legacyPublishedStateRequiresExplicitMigrationRule() throws Exception {
        String schema = "legacy_" + UUID.randomUUID().toString().replace("-", "");
        flyway(schema, "12").migrate();
        try (Connection connection = connection(schema)) {
            seed(connection);
            execute(connection, "update passports set status='PUBLISHED'");
        }
        assertThrows(org.flywaydb.core.api.FlywayException.class, () -> flyway(schema, "13").migrate());
        try (Connection connection = connection(schema)) {
            assertEquals("PUBLISHED", scalar(connection, "select status from passports"));
            assertEquals("0", scalar(connection, "select count(*) from information_schema.columns where table_schema='"
                    + schema + "' and table_name='passports' and column_name='published_data'"));
        }
    }
}
