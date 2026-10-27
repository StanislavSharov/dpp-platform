package com.stanislavsharov.dpp.common.audit;

import org.springframework.data.repository.Repository;
import java.util.UUID;

// No update/delete operations exposed by the application.
public interface NumberCorrectionAuditRepository extends Repository<NumberCorrectionAudit, UUID> {
    NumberCorrectionAudit save(NumberCorrectionAudit audit);
}
