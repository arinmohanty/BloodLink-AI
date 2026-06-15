package com.bloodlink.support;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Base for integration tests: a real PostgreSQL via Testcontainers. Flyway runs the
 * actual V1__init.sql, so these tests exercise the production schema and constraints
 * — crucially the partial-unique reservation index that backs the optimistic lock.
 * The pgvector image is used so the ai-schema's vector extension loads.
 */
@Testcontainers
@SpringBootTest
public abstract class AbstractIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("pgvector/pgvector:pg16")
                    .withDatabaseName("bloodlink")
                    .withUsername("bloodlink")
                    .withPassword("bloodlink");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("bloodlink.security.jwt-secret",
                () -> "test-secret-test-secret-test-secret-test-secret-test-secret-xx");
        registry.add("spring.profiles.active", () -> "test");
    }
}
