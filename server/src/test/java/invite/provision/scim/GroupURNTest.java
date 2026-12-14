package invite.provision.scim;

import invite.model.Role;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GroupURNTest {

    @Test
    void sanitizeRoleShortName() {
        String sanitizedRoleShortName = GroupURN.sanitizeRoleShortName("expected   SHORT  name &&^*&%&^* yep");
        assertEquals("expected_short_name_yep", sanitizedRoleShortName);
        //idempotency check
        assertEquals("expected_short_name_yep", GroupURN.sanitizeRoleShortName(sanitizedRoleShortName));

        String sanitizedName = GroupURN.sanitizeRoleShortName("request/path &^");
        assertEquals("request/path", sanitizedName);

        String sanitizedNameWithHyphen = GroupURN.sanitizeRoleShortName("request-path &^");
        assertEquals("request-path", sanitizedNameWithHyphen);
    }

    @Test
    void urnFromRole() {
        String identifier = UUID.randomUUID().toString();
        Role role = new Role();
        role.setShortName(GroupURN.sanitizeRoleShortName("expected   SHORT  name &&^*&%&^* yep"));
        role.setIdentifier(identifier);
        String urn = GroupURN.urnFromRole("prefix", role);
        assertEquals(String.format("prefix:%s:expected_short_name_yep", identifier), urn);
    }

    @Test
    void urnFromCrmRole() {
        Role role = new Role();
        role.setCrmRoleId(UUID.randomUUID().toString());
        role.setCrmRoleName("govconextverantwoordelijke");

        assertEquals("urn:mace:surfnet.nl:surfnet.nl:sab:role:govconextverantwoordelijke",
                GroupURN.urnFromRole("prefix", role));
        assertEquals("urn:govroam:govroam.nl:govconext.nl:gab:role:govconextverantwoordelijke",
                GroupURN.urnFromRole("prefix", "urn:govroam:govroam.nl:govconext.nl:gab", role));
    }
}
