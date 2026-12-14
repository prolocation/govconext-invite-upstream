package invite.provision.scim;


import invite.model.Role;
import org.springframework.util.StringUtils;

import java.text.Normalizer;

public class GroupURN {

    public static final String DEFAULT_CRM_URN_PREFIX = "urn:mace:surfnet.nl:surfnet.nl:sab";

    private GroupURN() {
    }

    public static String sanitizeRoleShortName(String shortName) {
        String normalizedShortName = Normalizer.normalize(shortName, Normalizer.Form.NFKD)
                .trim()
                .replaceAll(" +", " ")
                .replaceAll(" ", "_")
                .replaceAll("[^A-Za-z0-9_./-]", "")
                .replaceAll("_+", "_")
                .toLowerCase();
        return normalizedShortName.endsWith("_") ? normalizedShortName.substring(0, normalizedShortName.length() - 1) : normalizedShortName;
    }

    public static String urnFromRole(String groupUrnPrefix, Role role) {
        return urnFromRole(groupUrnPrefix, DEFAULT_CRM_URN_PREFIX, role);
    }

    public static String urnFromRole(String groupUrnPrefix, String crmUrnPrefix, Role role) {
        if (role.isTeamsOrigin()) {
            return role.getUrn();
        } else if (StringUtils.hasText(role.getCrmRoleId())) {
            return crmUrnPrefix + ":role:" + role.getCrmRoleName();
        }
        return String.format("%s:%s:%s",
                groupUrnPrefix,
                role.getIdentifier(),
                role.getShortName());
    }

}
