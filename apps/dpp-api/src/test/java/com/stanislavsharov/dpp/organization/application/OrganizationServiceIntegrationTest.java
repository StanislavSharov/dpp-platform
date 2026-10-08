package com.stanislavsharov.dpp.organization.application;

import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.organization.persistence.OrganizationRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Testcontainers
class OrganizationServiceIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:18-alpine");

    @Autowired
    private OrganizationService service;

    @Autowired
    private OrganizationRepository repository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void setUp() {
        transactionTemplate =
                new TransactionTemplate(transactionManager);

        repository.deleteAll();
    }
    @Test
    void createPersistsOrganization() {

        Organization created =
                service.create("Samsung", "samsung");

        assertNotNull(created.getId());

        Organization fromDatabase =
                repository.findById(created.getId())
                        .orElseThrow();

        assertEquals("Samsung", fromDatabase.getName());
        assertEquals("samsung", fromDatabase.getSlug());
        assertEquals(0L, fromDatabase.getVersion());
    }
    @Test
    void updateIsPersistedByTransactionalDirtyChecking() {

        Organization created =
                service.create("Samsung", "samsung");

        UUID id = created.getId();

        service.update(
                id,
                "Samsung Europe",
                "samsung-europe"
        );

        Organization fromDatabase =
                repository.findById(id)
                        .orElseThrow();

        assertEquals(
                "Samsung Europe",
                fromDatabase.getName()
        );

        assertEquals(
                "samsung-europe",
                fromDatabase.getSlug()
        );

        assertEquals(
                1L,
                fromDatabase.getVersion()
        );
    }

    @Test
    void staleUpdateCausesOptimisticLockingFailure() {

        Organization created =
                service.create("Samsung", "samsung");

        UUID id = created.getId();

        Organization transactionA =
                transactionTemplate.execute(status ->
                        repository.findById(id).orElseThrow()
                );

        Organization transactionB =
                transactionTemplate.execute(status ->
                        repository.findById(id).orElseThrow()
                );

        assertNotNull(transactionA);
        assertNotNull(transactionB);

        assertEquals(0L, transactionA.getVersion());
        assertEquals(0L, transactionB.getVersion());

        transactionA.update(
                "Samsung Europe",
                "samsung-europe"
        );

        transactionTemplate.executeWithoutResult(status ->
                repository.saveAndFlush(transactionA)
        );

        transactionB.update(
                "Samsung Slovakia",
                "samsung-slovakia"
        );

        assertThrows(
                OptimisticLockingFailureException.class,
                () -> transactionTemplate.executeWithoutResult(status ->
                        repository.saveAndFlush(transactionB)
                )
        );

        Organization finalState =
                repository.findById(id).orElseThrow();

        assertEquals(
                "Samsung Europe",
                finalState.getName()
        );

        assertEquals(1L, finalState.getVersion());
    }
}
