package invite.mail;

import invite.AbstractMailTest;
import invite.cron.IdPMetaDataResolver;
import invite.cron.IdentityProvider;
import invite.manage.EntityType;
import invite.model.Authority;
import invite.model.GroupedProviders;
import invite.model.Invitation;
import invite.model.InvitationRole;
import invite.model.Language;
import invite.model.Role;
import invite.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MailBoxTest extends AbstractMailTest {

    @Autowired
    private MailBox mailBox;

    @Autowired
    private JavaMailSender mailSender;

    @Test
    void sendInviteMail() {
        String htmlContent = doSendInviteMail(false, Authority.INVITER);

        assertTrue(htmlContent.contains("Wiki EN"));
        assertTrue(htmlContent.contains("You accept the invitation by logging in with govconext."));
        assertFalse(htmlContent.contains("You accept the invitation by logging in with govID"));
    }

    @Test
    void sendInviteMailForEduIDOnly() {
        String htmlContent = doSendInviteMail(true, Authority.GUEST);

        assertTrue(htmlContent.contains("Wiki EN"));
        assertFalse(htmlContent.contains("You accept the invitation by logging in with govconext"));
        assertTrue(htmlContent.contains("You accept the invitation by logging in with govID"));
    }

    @Test
    void sendInviteMailForEduIDOnlyForNonGuests() {
        String htmlContent = doSendInviteMail(true, Authority.MANAGER);

        assertTrue(htmlContent.contains("Wiki EN"));
        assertFalse(htmlContent.contains("You accept the invitation by logging in with govconext"));
        assertTrue(htmlContent.contains("You accept the invitation by logging in with govID"));
    }

    @Test
    void sendInviteMailShowsRoleExpirationDate() {
        User user = new User(false, "eppn", "sub", "example.com", "John", "Doe", "jdoe@example.com");
        Role role = new Role("name", "desc", application("1", EntityType.SAML20_SP), 365, false, false);
        //Small margin so a few ms of test execution time can't flip this to 9 complete days
        role.setDefaultExpiryDate(Instant.now().plus(10, ChronoUnit.DAYS).plus(1, ChronoUnit.HOURS));
        Invitation invitation = new Invitation(Authority.INVITER,
                "hash-expiration",
                "expiration@ex.com",
                false,
                false,
                "https://eduid.nl/trust/linked-institution",
                false,
                "Please join..",
                Language.en,
                user,
                Instant.now().plus(30, ChronoUnit.DAYS),
                Instant.now().plus(365, ChronoUnit.DAYS),
                Set.of(new InvitationRole(role)),
                Set.of(),
                null);
        mailBox.sendInviteMail(user, invitation, List.of(
                new GroupedProviders(
                        localManage.providerById(EntityType.SAML20_SP, "1"),
                        invitation.getRoles().stream().map(InvitationRole::getRole).toList(),
                        UUID.randomUUID().toString())
        ), Language.en, Optional.empty());
        MimeMessageParser mimeMessageParser = super.mailMessage();
        String htmlContent = mimeMessageParser.getHtmlContent();

        assertTrue(htmlContent.contains("for 10 days"));
    }

    @Test
    void sendInviteMailAttachesInstitutionLogo() throws Exception {
        byte[] pngBytes = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
        stubFor(get(urlPathEqualTo("/institution-logo")).willReturn(aResponse()
                .withHeader("Content-Type", "image/png")
                .withBody(pngBytes)));

        MimeMessageParser message = sendMailWithInstitutionLogo();

        String header = header(message);
        assertTrue(header.contains("cid:institutionLogo"));
        assertFalse(header.contains("cid:logoGovconext"));
        assertFalse(message.getHtmlContent().contains("data:image"));
        assertTrue(message.getContentIds().containsAll(Set.of("institutionLogo", "logoGovconext")));
        assertEquals("image/png", message.findAttachmentByCid("institutionLogo").getContentType().split(";")[0]);
        assertArrayEquals(pngBytes, message.findAttachmentByCid("institutionLogo").getInputStream().readAllBytes());
    }

    @Test
    void sendInviteMailFallsBackToGovconextLogoForSvg() throws Exception {
        stubFor(get(urlPathEqualTo("/institution-logo")).willReturn(aResponse()
                .withHeader("Content-Type", "image/svg+xml")
                .withBody("<svg xmlns=\"http://www.w3.org/2000/svg\"/>")));

        MimeMessageParser message = sendMailWithInstitutionLogo();

        String header = header(message);
        assertTrue(header.contains("cid:logoGovconext"));
        assertFalse(header.contains("cid:institutionLogo"));
        assertTrue(message.getContentIds().contains("logoGovconext"));
        assertFalse(message.getContentIds().contains("institutionLogo"));
    }

    private String header(MimeMessageParser message) {
        String html = message.getHtmlContent();
        return html.substring(html.indexOf("class=\"header\""), html.indexOf("class=\"head\""));
    }

    private MimeMessageParser sendMailWithInstitutionLogo() throws Exception {
        IdPMetaDataResolver resolver = mock(IdPMetaDataResolver.class);
        when(resolver.getIdentityProvider("example.com")).thenReturn(Optional.of(
                new IdentityProvider("Example", "Example", "http://localhost:8081/institution-logo")));
        MailBox logoMailBox = new MailBox(objectMapper, resolver, mailSender, "from@example.com", "contact@example.com",
                "http://localhost:3000", "http://localhost:4000", "test", localManage);
        User user = new User(false, "eppn", "sub", "example.com", "John", "Doe", "jdoe@example.com");
        Invitation invitation = new Invitation(Authority.GUEST, "hash", "nope@ex.com", false, false, null, false,
                "Please join..", Language.en, user,
                Instant.now().plus(30, ChronoUnit.DAYS), Instant.now().plus(365, ChronoUnit.DAYS),
                Set.of(new InvitationRole(new Role("name", "desc", application("1", EntityType.SAML20_SP), 365, false, false))),
                Set.of(), null);
        logoMailBox.sendInviteMail(user, invitation, List.of(), Language.en, Optional.empty());
        return super.mailMessage();
    }

    private String doSendInviteMail(boolean eduIDOnly, Authority intendedAuthority) {
        User user = new User(false, "eppn", "sub", "example.com", "John", "Doe", "jdoe@example.com");
        Invitation invitation = new Invitation(intendedAuthority,
                "hash",
                "nope@ex.com",
                false,
                eduIDOnly,
                "https://eduid.nl/trust/linked-institution",
                false,
                "Please join..",
                Language.en,
                user,
                Instant.now().plus(30, ChronoUnit.DAYS),
                Instant.now().plus(365, ChronoUnit.DAYS),
                Set.of(new InvitationRole(new Role("name", "desc", application("1", EntityType.SAML20_SP), 365, false, false)),
                        new InvitationRole(new Role("name", "desc", application("1", EntityType.SAML20_SP), 365, false, false))),
                Set.of(),
                null);
        mailBox.sendInviteMail(user, invitation, List.of(
                new GroupedProviders(
                        localManage.providerById(EntityType.SAML20_SP, "1"),
                        invitation.getRoles().stream().map(InvitationRole::getRole).toList(),
                        UUID.randomUUID().toString()),
                new GroupedProviders(
                        localManage.providerById(EntityType.SAML20_SP, "2"),
                        invitation.getRoles().stream().map(InvitationRole::getRole).toList(),
                        UUID.randomUUID().toString())
        ), Language.en, Optional.empty());
        MimeMessageParser mimeMessageParser = super.mailMessage();
        return mimeMessageParser.getHtmlContent();
    }


}