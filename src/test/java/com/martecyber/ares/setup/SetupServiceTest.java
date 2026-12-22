package com.martecyber.ares.setup;

import com.martecyber.ares.auth.AuthService;
import com.martecyber.ares.common.ConflictException;
import com.martecyber.ares.common.PlatformSettingRepository;
import com.martecyber.ares.common.PlatformSettingsService;
import com.martecyber.ares.organizations.OrganizationService;
import com.martecyber.ares.organizations.dto.CreateOrganizationRequest;
import com.martecyber.ares.users.Role;
import com.martecyber.ares.users.RoleRepository;
import com.martecyber.ares.users.UserRoleRepository;
import com.martecyber.ares.users.UserService;
import com.martecyber.ares.users.dto.UserSummaryDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SetupServiceTest {

    private PlatformSettingRepository settings;
    private PlatformSettingsService platform;
    private UserRoleRepository userRoles;
    private RoleRepository roles;
    private UserService users;
    private AuthService auth;
    private OrganizationService organizations;
    private SetupService service;

    @BeforeEach
    void setUp() {
        settings = mock(PlatformSettingRepository.class);
        platform = mock(PlatformSettingsService.class);
        userRoles = mock(UserRoleRepository.class);
        roles = mock(RoleRepository.class);
        users = mock(UserService.class);
        auth = mock(AuthService.class);
        organizations = mock(OrganizationService.class);
        service = new SetupService(settings, platform, userRoles, roles, users, auth, organizations,
            new TransactionTemplate(mock(PlatformTransactionManager.class)));
    }

    private String token() {
        // The token is only exposed through the log; read it back reflectively.
        try {
            var m = SetupService.class.getDeclaredMethod("ensureToken");
            m.setAccessible(true);
            return (String) m.invoke(service);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    private SetupRequest request(String token) {
        return new SetupRequest(token,
            new SetupRequest.Admin("root@acme.test", "Root", "a-long-enough-pass"),
            "Europe/Madrid", "https://ares.acme.test", null);
    }

    @Test
    void needsSetupOnlyWhenNoMarkerAndNoAdmin() {
        when(settings.existsById("setup_completed")).thenReturn(false);
        when(userRoles.countActiveByRoleCode("MSSP_ADMIN")).thenReturn(0L);
        assertTrue(service.needsSetup());

        when(userRoles.countActiveByRoleCode("MSSP_ADMIN")).thenReturn(1L);
        assertFalse(service.needsSetup(), "an existing admin means an already-configured instance");

        when(userRoles.countActiveByRoleCode("MSSP_ADMIN")).thenReturn(0L);
        when(settings.existsById("setup_completed")).thenReturn(true);
        assertFalse(service.needsSetup());
    }

    @Test
    void wrongTokenIsRejectedAndNothingIsCreated() {
        when(userRoles.countActiveByRoleCode("MSSP_ADMIN")).thenReturn(0L);
        var ex = assertThrows(ResponseStatusException.class, () -> service.complete(request("nope")));
        assertEquals(403, ex.getStatusCode().value());
        verify(users, never()).create(any());
    }

    @Test
    void refusesOnceSetupIsCompleted() {
        when(userRoles.countActiveByRoleCode("MSSP_ADMIN")).thenReturn(1L);
        assertThrows(ConflictException.class, () -> service.complete(request(token())));
        assertThrows(ConflictException.class, () -> service.verifyToken(token()));
        verify(users, never()).create(any());
    }

    @Test
    void completeCreatesAdminWithPlatformRoleAppliesSettingsAndRetiresToken() {
        when(userRoles.countActiveByRoleCode("MSSP_ADMIN")).thenReturn(0L);
        Role role = mock(Role.class);
        when(role.getId()).thenReturn(7L);
        when(roles.findByCode("MSSP_ADMIN")).thenReturn(Optional.of(role));
        UserSummaryDto created = mock(UserSummaryDto.class);
        when(created.id()).thenReturn(42L);
        when(users.create(any())).thenReturn(created);

        String first = token();
        service.complete(request(first));

        verify(users).assignRole(42L, 7L, 0L);
        verify(platform).setTimezone("Europe/Madrid");
        verify(platform).setPublicUrl("https://ares.acme.test");
        var saved = ArgumentCaptor.forClass(com.martecyber.ares.common.PlatformSetting.class);
        verify(settings).save(saved.capture());
        assertEquals("setup_completed", saved.getValue().getKey());
        verify(auth).login(eq("root@acme.test"), eq("a-long-enough-pass"), eq(null));
        assertTrue(!first.equals(token()), "the token is discarded after use");
    }

    @Test
    void createsTheOptionalFirstOrganization() {
        when(userRoles.countActiveByRoleCode("MSSP_ADMIN")).thenReturn(0L);
        Role role = mock(Role.class);
        when(roles.findByCode("MSSP_ADMIN")).thenReturn(Optional.of(role));
        UserSummaryDto created = mock(UserSummaryDto.class);
        when(users.create(any())).thenReturn(created);

        service.complete(new SetupRequest(token(),
            new SetupRequest.Admin("root@acme.test", "Root", "a-long-enough-pass"),
            "UTC", "", new SetupRequest.Organization("Acme Corp", "acme")));

        var org = ArgumentCaptor.forClass(CreateOrganizationRequest.class);
        verify(organizations).create(org.capture());
        assertEquals("acme", org.getValue().slug());
    }

    @Test
    void warnsWhileTheCredentialKeyIsThePlaceholder() {
        when(userRoles.countActiveByRoleCode("MSSP_ADMIN")).thenReturn(0L);
        org.springframework.test.util.ReflectionTestUtils.setField(service, "credentialKey",
            "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
        var req = mock(jakarta.servlet.http.HttpServletRequest.class);
        assertEquals(1, service.status(req).warnings().size());
        org.springframework.test.util.ReflectionTestUtils.setField(service, "credentialKey",
            "q83vEjRWeJq83vEjRWeJq83vEjRWeJq83vEjRWeJq8w="); // 32 bytes, not the placeholder
        assertTrue(service.status(req).warnings().isEmpty());
    }

    @Test
    void warnsWhenTheCredentialKeyIsTheWrongSize() {
        when(userRoles.countActiveByRoleCode("MSSP_ADMIN")).thenReturn(0L);
        // 48 bytes: what `openssl rand -base64 48` makes; encrypting with it fails at runtime
        org.springframework.test.util.ReflectionTestUtils.setField(service, "credentialKey",
            java.util.Base64.getEncoder().encodeToString(new byte[48]));
        var warnings = service.status(mock(jakarta.servlet.http.HttpServletRequest.class)).warnings();
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("48 bytes"), warnings.get(0));
    }
}
