package com.stanislavsharov.dpp.passportdraft.api;

import com.stanislavsharov.dpp.passportdraft.api.dto.PassportDraftResponse;
import com.stanislavsharov.dpp.passportdraft.domain.PassportDraft;
import org.springframework.stereotype.Component;

@Component
public class PassportDraftMapper {
    public PassportDraftResponse toResponse(PassportDraft draft) {
        return new PassportDraftResponse(draft.getId(), draft.getPassport().getId(), draft.getSchemaVersion().getId(),
                draft.getTitle(), draft.getData(), draft.getCreatedAt(), draft.getUpdatedAt(), draft.getVersion(),
                draft.getStatus(), draft.getValidatedAt());
    }
}
