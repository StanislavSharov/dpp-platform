package com.stanislavsharov.dpp.common.validation;

import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import com.stanislavsharov.dpp.membership.application.MemberShipService;
import com.stanislavsharov.dpp.membership.domain.MembershipRole;
import com.stanislavsharov.dpp.membership.persistence.MembershipRepository;
import com.stanislavsharov.dpp.organization.application.OrganizationService;
import com.stanislavsharov.dpp.organization.persistence.OrganizationRepository;
import com.stanislavsharov.dpp.user.application.UserService;
import com.stanislavsharov.dpp.user.persistence.UserRepository;
import com.stanislavsharov.dpp.product.persistence.ProductRepository;
import com.stanislavsharov.dpp.bulkimport.persistence.BulkImportJobRepository;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class IdentifierValidationTest {
    @Test
    void invalidIdsFailBeforeAnyDatabaseAccess() {
        var users = mock(UserRepository.class);
        var organizations = mock(OrganizationRepository.class);
        var memberships = mock(MembershipRepository.class);
        var userService = new UserService(users);
        var organizationService = new OrganizationService(organizations, users, memberships,
                mock(ProductRepository.class), mock(BulkImportJobRepository.class));
        var membershipService = new MemberShipService(memberships, users, organizations);
        UUID valid = UUID.randomUUID();
        for (UUID invalid : new UUID[]{null, new UUID(0, 0)}) {
            assertThrows(InvalidParameterException.class, () -> userService.findById(invalid));
            assertThrows(InvalidParameterException.class, () -> organizationService.findById(invalid));
            assertThrows(InvalidParameterException.class, () -> organizationService.update(invalid, "name", "slug"));
            assertThrows(InvalidParameterException.class, () -> organizationService.delete(invalid));
            assertThrows(InvalidParameterException.class, () -> membershipService.findById(invalid));
            assertThrows(InvalidParameterException.class, () -> membershipService.findAllByOrganizationId(invalid));
            assertThrows(InvalidParameterException.class, () -> membershipService.findByUserAndOrganizationId(valid, invalid));
            assertThrows(InvalidParameterException.class, () -> membershipService.findByUserAndOrganizationId(invalid, valid));
            assertThrows(InvalidParameterException.class, () -> membershipService.addMember(valid, invalid, MembershipRole.values()[0]));
            assertThrows(InvalidParameterException.class, () -> membershipService.addMember(invalid, valid, MembershipRole.values()[0]));
        }
        verifyNoInteractions(users, organizations, memberships);
    }
}
