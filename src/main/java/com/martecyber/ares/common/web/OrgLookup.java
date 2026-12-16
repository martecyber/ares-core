package com.martecyber.ares.common.web;

import com.martecyber.ares.common.NotFoundException;
import com.martecyber.ares.organizations.Organization;
import com.martecyber.ares.organizations.OrganizationRepository;
import com.martecyber.ares.users.OrgScopeService;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.servlet.HandlerMapping;

import java.util.Set;

/** What {@link OrgRef} and {@link ProjectRef} share: the organization the caller may see. */
final class OrgLookup {

    private final OrganizationRepository organizations;
    private final OrgScopeService orgScope;

    OrgLookup(OrganizationRepository organizations, OrgScopeService orgScope) {
        this.organizations = organizations;
        this.orgScope = orgScope;
    }

    static String variable(NativeWebRequest request, String name) {
        Object variables = request.getAttribute(
            HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
        Object value = variables instanceof java.util.Map<?, ?> map ? map.get(name) : null;
        if (value == null) throw new IllegalStateException("The path has no {" + name + "} variable");
        return value.toString();
    }

    Organization require(String slug) {
        Organization organization = organizations.findBySlugIgnoreCase(slug).orElse(null);
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (organization != null) {
            boolean visible = auth != null && !(auth instanceof AnonymousAuthenticationToken);
            if (visible) {
                Set<Long> accessible = orgScope.accessibleOrgIds(auth);
                visible = accessible == null || accessible.contains(organization.getId());
            }
            if (!visible) organization = null;
        }
        if (organization == null) throw new NotFoundException("Organization '" + slug + "' not found");
        return organization;
    }
}
