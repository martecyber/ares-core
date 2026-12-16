package com.martecyber.ares.common.web;

import com.martecyber.ares.common.NotFoundException;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.Arrays;
import java.util.List;

/** {@link QueryRef}. */
public class QueryRefResolver implements HandlerMethodArgumentResolver {

    private final EntityPaths paths;

    public QueryRefResolver(EntityPaths paths) {
        this.paths = paths;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(QueryRef.class);
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer container,
                                  NativeWebRequest request, WebDataBinderFactory binderFactory) throws Exception {
        QueryRef annotation = parameter.getParameterAnnotation(QueryRef.class);
        String name = annotation.name().isEmpty() ? annotation.value().parameter : annotation.name();
        String[] raw = annotation.path()
            ? new String[] {OrgLookup.variable(request, name)}
            : request.getParameterValues(name);
        List<String> values = raw == null ? List.of()
            : Arrays.stream(raw).flatMap(v -> Arrays.stream(v.split(","))).map(String::trim).filter(v -> !v.isEmpty()).toList();
        if (values.isEmpty()) {
            if (annotation.required()) throw new MissingServletRequestParameterException(name, "String");
            return null;
        }
        if (List.class.isAssignableFrom(parameter.getParameterType())) {
            return values.stream().map(v -> resolve(annotation.value(), v)).toList();
        }
        return resolve(annotation.value(), values.get(0));
    }

    private Long resolve(QueryRef.Kind kind, String code) {
        return paths.idByCode(kind, code)
            .orElseThrow(() -> new NotFoundException(kind.description + " '" + code + "' not found"));
    }
}
