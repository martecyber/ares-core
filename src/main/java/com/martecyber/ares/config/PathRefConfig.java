package com.martecyber.ares.config;

import com.martecyber.ares.common.web.AffectionRef;
import com.martecyber.ares.common.web.AssetRef;
import com.martecyber.ares.common.web.EntityPaths;
import com.martecyber.ares.common.web.EntityRefResolver;
import com.martecyber.ares.common.web.FindingRef;
import com.martecyber.ares.common.web.OrgRef;
import com.martecyber.ares.common.web.OrgRefResolver;
import com.martecyber.ares.common.web.ProjectRef;
import com.martecyber.ares.common.web.QueryRef;
import com.martecyber.ares.common.web.QueryRefResolver;
import com.martecyber.ares.common.web.ProjectRefResolver;
import com.martecyber.ares.organizations.OrganizationRepository;
import com.martecyber.ares.projects.ProjectRepository;
import com.martecyber.ares.users.OrgScopeService;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.PathParameter;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;
import java.util.List;

/** Wires the resolvers that turn code path variables into ids, and describes them in the spec. */
@Configuration
public class PathRefConfig implements WebMvcConfigurer {

    static {
        SpringDocUtils.getConfig().addAnnotationsToIgnore(OrgRef.class, ProjectRef.class,
            FindingRef.class, AffectionRef.class, AssetRef.class,
            QueryRef.class);
    }

    private final OrganizationRepository organizations;
    private final OrgScopeService orgScope;

    private final ProjectRepository projects;
    private final EntityPaths paths;

    public PathRefConfig(OrganizationRepository organizations, OrgScopeService orgScope, ProjectRepository projects,
                         @org.springframework.context.annotation.Lazy EntityPaths paths) {
        this.paths = paths;
        this.projects = projects;
        this.organizations = organizations;
        this.orgScope = orgScope;
    }

    @Override
    public void addInterceptors(org.springframework.web.servlet.config.annotation.InterceptorRegistry registry) {
        registry.addInterceptor(new com.martecyber.ares.common.web.RetiredParameterInterceptor()).addPathPatterns("/api/v1/**");
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new OrgRefResolver(organizations, orgScope));
        resolvers.add(new ProjectRefResolver(organizations, orgScope, projects));
        resolvers.add(new EntityRefResolver(organizations, orgScope, projects, paths));
        resolvers.add(new QueryRefResolver(paths));
    }

    @Bean
    OperationCustomizer codePathParameters() {
        return (operation, handler) -> {
            var parameters = Arrays.asList(handler.getMethodParameters());
            java.util.function.Predicate<Class<? extends java.lang.annotation.Annotation>> has =
                type -> parameters.stream().anyMatch(p -> p.hasParameterAnnotation(type));
            boolean finding = has.test(FindingRef.class) || has.test(AffectionRef.class);
            boolean project = finding || has.test(ProjectRef.class);
            if (project || has.test(OrgRef.class) || has.test(AssetRef.class)) {
                operation.addParametersItem(path("orgSlug", "Organization code"));
            }
            if (project) operation.addParametersItem(path("projectRef", "Project code without the organization prefix"));
            if (finding) operation.addParametersItem(path("findingRef", "Finding code without the project code"));
            if (has.test(AffectionRef.class)) operation.addParametersItem(path("affectionRef", "Affection number"));
            parameters.stream().map(p -> p.getParameterAnnotation(AssetRef.class)).filter(java.util.Objects::nonNull)
                .forEach(a -> operation.addParametersItem(path(a.value(), "Asset code without the organization prefix")));
            for (var p : parameters) {
                QueryRef q = p.getParameterAnnotation(QueryRef.class);
                if (q == null) continue;
                var parameter = new io.swagger.v3.oas.models.parameters.Parameter()
                    .in(q.path() ? "path" : "query").name(q.name().isEmpty() ? q.value().parameter : q.name())
                    .description(q.value().description).required(q.path() || q.required());
                operation.addParametersItem(java.util.List.class.isAssignableFrom(p.getParameterType())
                    ? parameter.schema(new io.swagger.v3.oas.models.media.ArraySchema().items(new io.swagger.v3.oas.models.media.StringSchema()))
                    : parameter.schema(new io.swagger.v3.oas.models.media.StringSchema()));
            }
            return operation;
        };
    }

    @Bean
    public org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer retiredBodyFields() {
        return builder -> builder.postConfigurer(mapper -> mapper.addHandler(new com.martecyber.ares.common.web.RetiredBodyFields()));
    }

    /** Variables of a path that no parameter of the handler reads are part of the contract all the same. */
    @Bean
    public org.springdoc.core.customizers.OpenApiCustomizer undeclaredPathVariables() {
        var variable = java.util.regex.Pattern.compile("\\{(\\w+)}");
        return api -> api.getPaths().forEach((path, item) -> item.readOperations().forEach(operation -> {
            var matcher = variable.matcher(path);
            while (matcher.find()) {
                String name = matcher.group(1);
                boolean declared = operation.getParameters() != null && operation.getParameters().stream()
                    .anyMatch(p -> name.equals(p.getName()) && "path".equals(p.getIn()));
                if (!declared) {
                    operation.addParametersItem(path(name, switch (name) {
                        case "orgSlug" -> "Organization code";
                        case "projectRef" -> "Project code without the organization prefix";
                        default -> name;
                    }));
                }
            }
        }));
    }

    private static PathParameter path(String name, String description) {
        PathParameter parameter = new PathParameter();
        parameter.name(name).description(description).schema(new StringSchema());
        return parameter;
    }
}
