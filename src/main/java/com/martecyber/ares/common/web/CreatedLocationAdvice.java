package com.martecyber.ares.common.web;

import com.martecyber.ares.assets.AssetResponse;
import com.martecyber.ares.findings.dto.FindingDto;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.PathContainer;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/**
 * The {@code Location} of a 201, decided in one place and only ever sent when a {@code GET} answers
 * there: what the controller set if that is so, the canonical path of a resource addressed by code,
 * or the item under the collection that was posted to.
 */
@ControllerAdvice
public class CreatedLocationAdvice implements ResponseBodyAdvice<Object> {

    private final ObjectProvider<RequestMappingHandlerMapping> mappings;
    private final ObjectProvider<EntityPaths> paths;

    public CreatedLocationAdvice(
            @org.springframework.beans.factory.annotation.Qualifier("requestMappingHandlerMapping")
            ObjectProvider<RequestMappingHandlerMapping> mappings,
            ObjectProvider<EntityPaths> paths) {
        this.mappings = mappings;
        this.paths = paths;
    }

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converter) {
        return true;
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType contentType,
                                  Class<? extends HttpMessageConverter<?>> converter,
                                  ServerHttpRequest request, ServerHttpResponse response) {
        if (!HttpMethod.POST.equals(request.getMethod())
                || !(response instanceof ServletServerHttpResponse servlet)
                || servlet.getServletResponse().getStatus() != 201) {
            return body;
        }
        HttpHeaders headers = response.getHeaders();
        String location = headers.getFirst(HttpHeaders.LOCATION);
        if (location == null || !readable(location)) location = locate(body, request.getURI().getRawPath());
        if (location == null) headers.remove(HttpHeaders.LOCATION);
        else headers.set(HttpHeaders.LOCATION, location);
        return body;
    }

    private String locate(Object body, String collection) {
        if (body instanceof AssetResponse asset) return "/api/v1" + paths.getObject().pathOf("assets", asset.id());
        if (body instanceof FindingDto finding) return "/api/v1" + paths.getObject().pathOf("findings", finding.id());
        Object id = property(body, "id");
        if (id == null) return null;
        String item = collection + "/" + id;
        return readable(item) ? item : null;
    }

    private static Object property(Object body, String name) {
        if (body == null) return null;
        try {
            var accessor = body.getClass().getMethod(body.getClass().isRecord() ? name : "getId");
            accessor.setAccessible(true);
            return accessor.invoke(body);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private boolean readable(String path) {
        PathContainer wanted = PathContainer.parsePath(path);
        return mappings.getObject().getHandlerMethods().keySet().stream()
            .filter(info -> info.getMethodsCondition().getMethods().contains(RequestMethod.GET))
            .anyMatch(info -> info.getPathPatternsCondition() != null
                ? info.getPathPatternsCondition().getPatterns().stream().anyMatch(p -> p.matches(wanted))
                : info.getPatternValues().stream()
                    .anyMatch(p -> new org.springframework.util.AntPathMatcher().match(p, path)));
    }
}
