package com.martecyber.ares.common.web;

import com.martecyber.ares.organizations.OrganizationRepository;
import com.martecyber.ares.users.OrgScopeService;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

public class OrgRefResolver implements HandlerMethodArgumentResolver {

    private final OrgLookup lookup;

    public OrgRefResolver(OrganizationRepository organizations, OrgScopeService orgScope) {
        this.lookup = new OrgLookup(organizations, orgScope);
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(OrgRef.class);
    }

    @Override
    public Long resolveArgument(MethodParameter parameter, ModelAndViewContainer container,
                                NativeWebRequest request, WebDataBinderFactory binderFactory) {
        return lookup.require(OrgLookup.variable(request, "orgSlug")).getId();
    }
}
