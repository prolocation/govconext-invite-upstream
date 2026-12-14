package invite.aggregation;

import invite.manage.EntityType;
import invite.manage.Manage;
import invite.model.Application;
import invite.model.ApplicationUsage;
import invite.model.Authority;
import invite.model.Organisation;
import invite.model.Role;
import invite.model.User;
import invite.model.UserRole;
import invite.repository.UserRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AttributeAggregatorCrmUrnPrefixTest {

    @Test
    void customCrmUrnPrefix() {
        Role role = new Role();
        role.setCrmRoleId("crm-role-id");
        role.setCrmRoleName("govconextverantwoordelijke");
        role.setOrganisation(new Organisation("org-guid", "Prolocation", "PROLO"));
        role.setApplicationUsages(Set.of(
                new ApplicationUsage(new Application("1", EntityType.SAML20_SP), "https://landing")));
        User user = new User();
        user.addUserRole(new UserRole(Authority.GUEST, role));

        UserRepository userRepository = mock(UserRepository.class);
        when(userRepository.findBySubIgnoreCase("sub")).thenReturn(Optional.of(user));
        Manage manage = mock(Manage.class);
        when(manage.providerByEntityID(EntityType.SAML20_SP, "https://sp")).thenReturn(Optional.of(Map.of("id", "1")));

        String prefix = "urn:govroam:govroam.nl:govconext.nl:gab";
        List<Map<String, String>> result = new AttributeAggregatorController(userRepository, manage, "group-prefix", prefix)
                .getGroupMemberships("sub", "https://sp").getBody();

        assertEquals(List.of(
                Map.of("autorisatie", prefix + ":role:govconextverantwoordelijke"),
                Map.of("autorisatie", prefix + ":organizationCode:PROLO"),
                Map.of("autorisatie", prefix + ":organizationGUID:org-guid")), result);
    }
}
