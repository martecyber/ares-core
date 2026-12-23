package com.martecyber.ares.plugins;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.martecyber.ares.common.PlatformVersions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InstanceVersionsTest {

    @AfterEach
    void clearRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    private static InstanceVersions running(String api) {
        PlatformVersions platform = mock(PlatformVersions.class);
        when(platform.api()).thenReturn(api);
        return new InstanceVersions(platform);
    }

    @Test
    void takesTheApiFromTheBuildAndTheUiFromTheRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(InstanceVersions.UI_VERSION_HEADER, "1.0.0-beta23");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        InstanceVersions versions = running("1.0.0-beta30+abc1234");

        assertThat(versions.api()).isEqualTo("1.0.0-beta30");
        assertThat(versions.ui()).isEqualTo("1.0.0-beta23");
    }

    @Test
    void anUnknownVersionRestrictsNothing() {
        InstanceVersions versions = running("dev");

        assertThat(versions.api()).isNull();
        assertThat(versions.ui()).isNull();
        assertThat(PluginVersionRange.isInRange(versions.ui(), "1.0.0-beta99", null)).isTrue();
    }
}
