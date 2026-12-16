package com.martecyber.ares.common.web;

import com.martecyber.ares.common.EntityCodes;
import com.martecyber.ares.common.NotFoundException;
import com.martecyber.ares.organizations.Organization;
import com.martecyber.ares.organizations.OrganizationRepository;
import com.martecyber.ares.projects.Project;
import com.martecyber.ares.projects.ProjectRepository;
import com.martecyber.ares.users.OrgScopeService;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.Optional;

public class ProjectRefResolver implements HandlerMethodArgumentResolver {

    private final OrgLookup lookup;
    private final ProjectRepository projects;

    public ProjectRefResolver(OrganizationRepository organizations, OrgScopeService orgScope,
                              ProjectRepository projects) {
        this.lookup = new OrgLookup(organizations, orgScope);
        this.projects = projects;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(ProjectRef.class);
    }

    @Override
    public Long resolveArgument(MethodParameter parameter, ModelAndViewContainer container,
                                NativeWebRequest request, WebDataBinderFactory binderFactory) {
        return find(lookup.require(OrgLookup.variable(request, "orgSlug")), request).getId();
    }

    Project find(Organization organization, NativeWebRequest request) {
        String ref = OrgLookup.variable(request, "projectRef");
        return find(organization, ref)
            .orElseThrow(() -> new NotFoundException("Project '" + ref + "' not found"));
    }

    private Optional<Project> find(Organization organization, String ref) {
        Optional<Project> found = projects
            .findByCodeIgnoreCase(EntityCodes.orgPrefix(organization.getSlug()) + "-" + ref)
            // codes written before the prefix rule are addressed whole
            .or(() -> projects.findByCodeIgnoreCase(ref));
        // and projects that never got a code, by id
        if (found.isEmpty() && ref.matches("[0-9]{1,18}")) {
            found = projects.findById(Long.parseLong(ref)).filter(p -> p.getCode() == null);
        }
        return found.filter(p -> organization.getId().equals(p.getOrganizationId()));
    }
}
