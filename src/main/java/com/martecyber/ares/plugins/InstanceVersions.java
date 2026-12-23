package com.martecyber.ares.plugins;

import com.martecyber.ares.common.PlatformVersions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.function.Supplier;

/**
 * The ares-core and ares-ui versions a plugin's declared ranges are checked against. The api
 * version is this jar's own (see {@link PlatformVersions}); the UI's is only known to the UI,
 * which sends it on every request in {@value #UI_VERSION_HEADER}. A version that isn't known
 * ({@code null}) doesn't restrict anything, see {@link PluginVersionRange}.
 */
@Component
public class InstanceVersions {

    static final String UI_VERSION_HEADER = "X-Ares-UI-Version";

    private final Supplier<String> api;
    private final Supplier<String> ui;

    @Autowired
    public InstanceVersions(PlatformVersions platform) {
        this(platform::api, InstanceVersions::uiVersionOfCurrentRequest);
    }

    InstanceVersions(Supplier<String> api, Supplier<String> ui) {
        this.api = api;
        this.ui = ui;
    }

    String api() { return known(api.get()); }

    /** Only meaningful on the request's own thread: read it before handing work to another one. */
    String ui() { return known(ui.get()); }

    private static String uiVersionOfCurrentRequest() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes request
            ? request.getRequest().getHeader(UI_VERSION_HEADER)
            : null;
    }

    /** {@code null} for a development build; build metadata ({@code +sha}) doesn't take part. */
    private static String known(String version) {
        if (version == null || version.isBlank() || "dev".equals(version)) return null;
        return version.trim().split("\\+", 2)[0];
    }
}
