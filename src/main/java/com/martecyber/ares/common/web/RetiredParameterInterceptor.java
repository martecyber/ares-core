package com.martecyber.ares.common.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Map;

/**
 * Rejects the numeric filters that {@link QueryRef} replaced. Spring ignores unknown parameters, so
 * an old script would otherwise get the unfiltered list and take it for the filtered one.
 */
public class RetiredParameterInterceptor implements HandlerInterceptor {

    private static final Map<String, String> RETIRED = Map.of(
        "organizationId", "organization", "orgId", "organization",
        "projectId", "project", "projectIds", "project",
        "assetId", "asset", "findingId", "finding",
        "fromIds", "from", "fromAssetId", "from", "toAssetId", "to");

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod method)) return true;
        boolean filtersByCode = false;
        for (var parameter : method.getMethodParameters()) {
            if (parameter.hasParameterAnnotation(QueryRef.class)) { filtersByCode = true; break; }
        }
        if (!filtersByCode) return true;
        for (var entry : RETIRED.entrySet()) {
            if (request.getParameter(entry.getKey()) != null) {
                throw new IllegalArgumentException("Unknown parameter '" + entry.getKey()
                    + "': use '" + entry.getValue() + "' with a code");
            }
        }
        return true;
    }
}
