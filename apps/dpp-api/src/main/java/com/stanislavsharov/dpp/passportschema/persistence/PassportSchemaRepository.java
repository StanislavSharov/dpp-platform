package com.stanislavsharov.dpp.passportschema.persistence;

import com.stanislavsharov.dpp.passportschema.domain.PassportSchema;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PassportSchemaRepository extends JpaRepository<PassportSchema, UUID> {
    List<PassportSchema> findAllByCategory_Id(UUID categoryId);
    Optional<PassportSchema> findByCategory_IdAndCode(UUID categoryId, String code);
    boolean existsByCategory_IdAndCode(UUID categoryId, String code);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from PassportSchema s where s.id = :id")
    Optional<PassportSchema> findByIdForUpdate(@Param("id") UUID id);
}
