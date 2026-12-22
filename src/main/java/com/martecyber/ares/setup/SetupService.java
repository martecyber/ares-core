package com.martecyber.ares.setup;

import com.martecyber.ares.auth.AuthService;
import com.martecyber.ares.auth.dto.LoginResponse;
import com.martecyber.ares.common.ConflictException;
import com.martecyber.ares.common.PlatformSetting;
import com.martecyber.ares.common.PlatformSettingRepository;
import com.martecyber.ares.common.PlatformSettingsService;
import com.martecyber.ares.organizations.OrganizationService;
import com.martecyber.ares.organizations.dto.CreateOrganizationRequest;
import com.martecyber.ares.users.Role;
import com.martecyber.ares.users.RoleRepository;
import com.martecyber.ares.users.UserRoleRepository;
import com.martecyber.ares.users.UserService;
import com.martecyber.ares.users.dto.CreateUserRequest;
import com.martecyber.ares.users.dto.UserSummaryDto;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

/**
 * First-run setup: creates the platform's first administrator and basic settings.
 *
 * <p>An instance "needs setup" while no {@code setup_completed} marker exists <em>and</em> no
 * active user holds {@code MSSP_ADMIN}. The second condition keeps every pre-existing deployment
 * (which already has an admin) from ever seeing the wizard, without needing a data migration.
 *
 * <p>The setup endpoints are public, so whoever reaches them first would otherwise own the
 * instance. To prevent that, a random bootstrap token is generated at startup, printed to the
 * server log only, and required by every write. It lives in memory: a restart issues a new one,
 * and it is discarded once setup completes. Single-instance by design.
 */
@Service
public class SetupService {

    private static final Logger log = LoggerFactory.getLogger(SetupService.class);

    static final String KEY_SETUP_COMPLETED = "setup_completed";
    static final String ADMIN_ROLE = "MSSP_ADMIN";
    /** Platform-wide role assignment (no organization scope). */
    private static final long PLATFORM_ORG = 0L;

    private final PlatformSettingRepository settings;
    private final PlatformSettingsService platform;
    private final UserRoleRepository userRoles;
    private final RoleRepository roles;
    private final UserService users;
    private final AuthService auth;
    private final OrganizationService organizations;
    private final TransactionTemplate tx;

    /** The placeholder key shipped in application.yml: anyone can decrypt credentials stored with it. */
    private static final String DEFAULT_CREDENTIAL_KEY = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=";
    @Value("${ares.integrations.credential-key:}")
    private String credentialKey;

    private final SecureRandom random = new SecureRandom();
    private final ReentrantLock lock = new ReentrantLock();
    private volatile String bootstrapToken;

    public SetupService(PlatformSettingRepository settings, PlatformSettingsService platform,
                        UserRoleRepository userRoles, RoleRepository roles, UserService users,
                        AuthService auth, OrganizationService organizations, TransactionTemplate tx) {
        this.settings = settings;
        this.platform = platform;
        this.userRoles = userRoles;
        this.roles = roles;
        this.users = users;
        this.auth = auth;
        this.organizations = organizations;
        this.tx = tx;
    }

    public boolean needsSetup() {
        return !settings.existsById(KEY_SETUP_COMPLETED)
            && userRoles.countActiveByRoleCode(ADMIN_ROLE) == 0;
    }

    public SetupStatusResponse status(HttpServletRequest req) {
        boolean needs = needsSetup();
        return new SetupStatusResponse(needs, platform.getTimezone(),
            needs ? platform.resolveBaseUrl(req) : "", needs ? warnings() : List.of());
    }

    private List<String> warnings() {
        List<String> out = new ArrayList<>();
        if (credentialKey == null || credentialKey.isBlank() || DEFAULT_CREDENTIAL_KEY.equals(credentialKey)) {
            out.add("ARES_INTEGRATION_CREDENTIAL_KEY is the built-in placeholder, so integration credentials "
                + "are not really protected. Set your own (openssl rand -base64 32) before adding integrations.");
        }
        String problem = com.martecyber.ares.integrations.CredentialEncryptionService.problemWith(credentialKey);
        if (problem != null && credentialKey != null && !credentialKey.isBlank()) {
            out.add("ARES_INTEGRATION_CREDENTIAL_KEY cannot be used: " + problem + ". Integration credentials and "
                + "API keys cannot be saved until it is fixed.");
        }
        return out;
    }

    /** Prints the bootstrap token once the app is up, if the instance still needs setup. */
    @EventListener(ApplicationReadyEvent.class)
    public void announceToken() {
        if (!needsSetup()) return;
        log.warn("""

            ==================================================================
             Ares has not been set up yet.
             Open the web UI and enter this bootstrap token to create the
             first administrator:

               {}

             The token changes on every restart and is only valid until the
             setup is completed.
            ==================================================================
            """, ensureToken());
    }

    public void verifyToken(String provided) {
        requireSetupOpen();
        requireValidToken(provided);
    }

    /**
     * Creates the administrator and applies the settings in one transaction, then signs the new
     * administrator in. Serialised so two concurrent callers cannot both succeed.
     */
    public LoginResponse complete(SetupRequest req) {
        lock.lock();
        try {
            requireSetupOpen();
            requireValidToken(req.bootstrapToken());
            Role adminRole = roles.findByCode(ADMIN_ROLE).orElseThrow(
                () -> new IllegalStateException("Role " + ADMIN_ROLE + " is missing"));

            tx.executeWithoutResult(status -> {
                UserSummaryDto created = users.create(new CreateUserRequest(
                    req.admin().email(), req.admin().displayName(), req.admin().password()));
                users.assignRole(created.id(), adminRole.getId(), PLATFORM_ORG);
                if (req.organization() != null) {
                    organizations.create(new CreateOrganizationRequest(
                        req.organization().name(), req.organization().slug(), null));
                }
                platform.setTimezone(req.timezone());
                platform.setPublicUrl(req.publicUrl() == null ? "" : req.publicUrl());
                PlatformSetting done = new PlatformSetting();
                done.setKey(KEY_SETUP_COMPLETED);
                done.setValue("true");
                settings.save(done);
            });
            bootstrapToken = null;
            log.info("First-run setup completed; administrator {} created", req.admin().email());
        } finally {
            lock.unlock();
        }
        return auth.login(req.admin().email(), req.admin().password(), null);
    }

    private void requireSetupOpen() {
        if (!needsSetup()) {
            throw new ConflictException("Setup has already been completed");
        }
    }

    private void requireValidToken(String provided) {
        String expected = ensureToken();
        boolean ok = provided != null && MessageDigest.isEqual(
            expected.getBytes(StandardCharsets.UTF_8), provided.trim().getBytes(StandardCharsets.UTF_8));
        if (!ok) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid bootstrap token");
        }
    }

    private String ensureToken() {
        String t = bootstrapToken;
        if (t == null) {
            synchronized (this) {
                if (bootstrapToken == null) {
                    byte[] raw = new byte[24];
                    random.nextBytes(raw);
                    bootstrapToken = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
                }
                t = bootstrapToken;
            }
        }
        return t;
    }
}
