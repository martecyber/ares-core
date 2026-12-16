package com.martecyber.ares.common.web;

import com.martecyber.ares.common.NotFoundException;
import com.martecyber.ares.findings.Finding;
import com.martecyber.ares.organizations.Organization;
import com.martecyber.ares.organizations.OrganizationRepository;
import com.martecyber.ares.projects.Project;
import com.martecyber.ares.projects.ProjectRepository;
import com.martecyber.ares.users.OrgScopeService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.regex.Pattern;

/** {@link FindingRef}, {@link AffectionRef} and {@link AssetRef}. */
public class EntityRefResolver implements HandlerMethodArgumentResolver {

    private final OrgLookup lookup;
    private final ProjectRefResolver projectResolver;
    private final EntityPaths paths;

    public EntityRefResolver(OrganizationRepository organizations, OrgScopeService orgScope,
                             ProjectRepository projects, EntityPaths paths) {
        this.lookup = new OrgLookup(organizations, orgScope);
        this.projectResolver = new ProjectRefResolver(organizations, orgScope, projects);
        this.paths = paths;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(FindingRef.class)
            || parameter.hasParameterAnnotation(AffectionRef.class)
            || parameter.hasParameterAnnotation(AssetRef.class);
    }

    @Override
    public Long resolveArgument(MethodParameter parameter, ModelAndViewContainer container,
                                NativeWebRequest request, WebDataBinderFactory binderFactory) {
        Organization organization = lookup.require(OrgLookup.variable(request, "orgSlug"));
        AssetRef assetRef = parameter.getParameterAnnotation(AssetRef.class);
        if (assetRef != null) {
            String ref = OrgLookup.variable(request, assetRef.value());
            return paths.asset(organization, ref)
                .orElseThrow(() -> new NotFoundException("Asset '" + ref + "' not found")).getId();
        }
        Finding finding = finding(organization, request);
        if (parameter.hasParameterAnnotation(FindingRef.class)) return finding.getId();
        String ref = OrgLookup.variable(request, "affectionRef");
        return paths.affection(finding, ref)
            .orElseThrow(() -> new NotFoundException("Affection '" + ref + "' not found")).getId();
    }

    private Finding finding(Organization organization, NativeWebRequest request) {
        Project project = projectResolver.find(organization, request);
        String ref = OrgLookup.variable(request, "findingRef");
        return paths.finding(project, ref).orElseGet(() -> {
            Finding moved = paths.findingPreviouslyAt(project, ref)
                .orElseThrow(() -> new NotFoundException("Finding '" + ref + "' not found"));
            HttpServletRequest http = request.getNativeRequest(HttpServletRequest.class);
            String location = http.getRequestURI().replaceFirst("(?i)/findings/" + Pattern.quote(ref) + "(?=/|$)",
                "/findings/" + EntityPaths.ref(moved.getCode(), project.getCode(), moved.getId()));
            throw new CodeMovedException(http.getQueryString() == null ? location : location + "?" + http.getQueryString());
        });
    }
}
