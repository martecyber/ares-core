package com.martecyber.ares.api;

import com.martecyber.ares.common.web.ByCode;
import io.swagger.v3.oas.annotations.Operation;
import com.martecyber.ares.common.web.ByCode;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.persistence.Entity;
import jakarta.validation.Valid;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.io.IOException;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Enforces docs/API_CONVENTIONS.md on the controllers of ares-core (plugin controllers are not on
 * this classpath). It is a ratchet: violations that already existed are listed in the baseline file,
 * a new one fails the build, and so does a baseline entry that no longer happens.
 *
 * <p>Regenerate the baseline with {@code mvn test -Dtest=ApiConventionsTest -Dapi.baseline.update=true}.
 */
class ApiConventionsTest {

    private static final Path BASELINE = Path.of("src/test/resources/api-conventions-baseline.txt");

    /** Internal and agent endpoints (section 1): not published, not subject to these rules. */
    private static final List<String> EXEMPT = List.of("/api/v1/agent/", "/api/v1/cli/",
        "/api/v1/users/me/cli-device-auth", "/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/auth/logout");

    /** Maps that are the contract: dictionaries with dynamic keys, or free-form JSON. */
    private static final Set<String> OPEN_BODIES = Set.of(
        // dictionaries keyed by id, type or whatever the integration plugin reports
        "GET /api/v1/assets/service-hosts",
        "GET /api/v1/assets/type-counts",
        "GET /api/v1/assets/visibility-aggregates",
        "GET /api/v1/organizations/{orgSlug}/projects/{projectRef}/scope-status",
        "GET /api/v1/integrations/{integrationId}/greenbone-tasks",
        "GET /api/v1/integrations/{integrationId}/mssp-accounts",
        // the report's data model, which depends on the fields and templates of the installation
        "GET /api/v1/reports/{reportId}/export-json",
        "GET /api/v1/reports/{reportId}/preview",
        // payloads defined by whoever calls
        "POST /api/v1/webhooks/in/{token}",
        "POST /api/v1/workflows/{workflowId}/triggers/{triggerId}/run");

    private static final Pattern VARIABLE = Pattern.compile("\\{(\\w+)(?::[^}]*)?}");
    private static final Set<String> CODED_COLLECTIONS =
        Set.of("organizations", "projects", "findings", "affections", "assets");
    private static final Set<String> CODED_IDS =
        Set.of("organizationId", "orgId", "projectId", "engId", "findingId", "affectionId", "assetId");

    private static final Pattern CODED_REFERENCE =
        Pattern.compile("(?i)\\w*(organization|org|project|finding|asset|affects|detectedAt)Ids?");

    @Test
    void controllersFollowTheApiConventions() throws Exception {
        SortedSet<String> found = violations();
        if (Boolean.getBoolean("api.baseline.update")) {
            Files.createDirectories(BASELINE.getParent());
            Files.write(BASELINE, found, StandardCharsets.UTF_8);
        }
        Set<String> baseline = readBaseline();

        SortedSet<String> added = new TreeSet<>(found);
        added.removeAll(baseline);
        SortedSet<String> fixed = new TreeSet<>(baseline);
        fixed.removeAll(found);

        assertTrue(added.isEmpty(), "New API convention violations (see docs/API_CONVENTIONS.md):\n"
            + String.join("\n", added));
        assertTrue(fixed.isEmpty(), "Fixed violations still listed, remove them from " + BASELINE + ":\n"
            + String.join("\n", fixed));
    }

    private static Set<String> readBaseline() throws IOException {
        return Files.exists(BASELINE) ? new HashSet<>(Files.readAllLines(BASELINE)) : Set.of();
    }

    private static SortedSet<String> violations() throws ClassNotFoundException {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(Controller.class));

        SortedSet<String> out = new TreeSet<>();
        Map<String, List<String>> operationIds = new HashMap<>();
        int endpoints = 0;

        for (var definition : scanner.findCandidateComponents("com.martecyber.ares")) {
            Class<?> controller = Class.forName(definition.getBeanClassName());
            var onClass = AnnotatedElementUtils.findMergedAnnotation(controller, RequestMapping.class);
            String base = onClass == null || onClass.path().length == 0 ? "" : onClass.path()[0];

            for (Method method : controller.getDeclaredMethods()) {
                var mapping = AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
                if (mapping == null) continue;
                String[] paths = mapping.path().length == 0 ? new String[] {""} : mapping.path();
                for (String suffix : paths) {
                    String path = join(base, suffix);
                    if (EXEMPT.stream().anyMatch(path::startsWith)) continue;
                    for (RequestMethod verb : mapping.method()) {
                        endpoints++;
                        String endpoint = verb + " " + path;
                        check(controller, method, verb, path, endpoint, out, operationIds);
                    }
                }
            }
        }
        assertTrue(endpoints > 300, "Controller scan looks broken: only " + endpoints + " endpoints found");

        operationIds.forEach((id, where) -> {
            if (where.size() > 1) where.forEach(e -> out.add("duplicate-operation-id  " + e));
        });
        return out;
    }

    private static String join(String base, String suffix) {
        String path = ("/" + base + "/" + suffix).replaceAll("/{2,}", "/");
        return path.length() > 1 && path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
    }

    private static void check(Class<?> controller, Method method, RequestMethod verb, String path,
                              String endpoint, Set<String> out, Map<String, List<String>> operationIds) {
        String[] segments = path.split("/");
        for (int i = 0; i < segments.length; i++) {
            Matcher m = VARIABLE.matcher(segments[i]);
            if (!m.matches()) continue;
            String name = m.group(1);
            if (name.equals("id")) out.add("bare-id  " + endpoint);
            if (CODED_IDS.contains(name) || (name.equals("id") && CODED_COLLECTIONS.contains(segments[i - 1]))) {
                out.add("numeric-id-for-coded-resource  " + endpoint);
            }
        }
        // /api/v1/<collection>/{x}: a resource owned by another one, addressed at the top level.
        if (segments.length > 4 && Set.of("projects", "findings", "affections", "assets").contains(segments[3])
                && segments[4].startsWith("{")) {
            out.add("not-nested-under-owner  " + endpoint);
        }
        if (path.matches(".*/(toggle|enabled|disabled)$")) out.add("flag-sub-path  " + endpoint);
        if (path.startsWith("/api/v1/profile")) out.add("profile-instead-of-users-me  " + endpoint);

        // a resource handed back as-is answers 200 unless told otherwise
        if (verb == RequestMethod.POST && operationIdOf(method).startsWith("create")
                && method.getReturnType() != ResponseEntity.class
                && !method.isAnnotationPresent(ResponseStatus.class)) {
            out.add("create-without-201  " + endpoint);
        }
        // queued work is answered with 202 and the job or task, never a bare id
        if (verb == RequestMethod.POST && method.getReturnType() == Long.class) out.add("bare-id-response  " + endpoint);
        if (!OPEN_BODIES.contains(endpoint) && isLoose(method.getGenericReturnType())) out.add("untyped-response  " + endpoint);
        if (mentions(method.getGenericReturnType(), Page.class)) out.add("spring-page  " + endpoint);

        for (Parameter p : method.getParameters()) {
            // not a convention but the same walk catches it: Spring only fails on this at request time
            var variable = p.getAnnotation(org.springframework.web.bind.annotation.PathVariable.class);
            if (variable != null) {
                String bound = !variable.name().isEmpty() ? variable.name()
                    : !variable.value().isEmpty() ? variable.value() : p.getName();
                if (variable.required() && !path.matches(".*\\{" + bound + "(:[^}]*)?}.*")) {
                    out.add("unbound-path-variable  " + endpoint);
                }
            }
            RequestParam query = p.getAnnotation(RequestParam.class);
            if (query != null) {
                String name = !query.name().isEmpty() ? query.name()
                    : !query.value().isEmpty() ? query.value() : p.getName();
                if (CODED_IDS.contains(name)) out.add("numeric-id-for-coded-resource  " + endpoint);
            }
            if (p.isAnnotationPresent(RequestBody.class)) {
                if (verb == RequestMethod.DELETE) out.add("delete-with-body  " + endpoint);
                if (takesInternalIds(p.getParameterizedType(), new HashSet<>())) out.add("internal-id-in-body  " + endpoint);
                if (!OPEN_BODIES.contains(endpoint) && isLoose(p.getParameterizedType())) {
                    out.add("untyped-request  " + endpoint);
                } else if (p.getType().isRecord() && !p.isAnnotationPresent(Valid.class)
                        && !p.isAnnotationPresent(Validated.class)) {
                    out.add("unvalidated-request  " + endpoint);
                }
            }
        }

        if (!controller.isAnnotationPresent(Tag.class)) out.add("missing-tag  " + endpoint);
        Operation operation = method.getAnnotation(Operation.class);
        if (operation == null || operation.summary().isBlank() || operation.operationId().isBlank()) {
            out.add("missing-operation  " + endpoint);
        } else {
            operationIds.computeIfAbsent(operation.operationId(), k -> new ArrayList<>()).add(endpoint);
        }
    }

    private static String operationIdOf(Method method) {
        Operation operation = method.getAnnotation(Operation.class);
        return operation == null ? "" : operation.operationId();
    }

    /** A request names things by code: a field holding their ids has to be a {@link ByCode} one. */
    private static boolean takesInternalIds(Type type, Set<Class<?>> seen) {
        if (type instanceof ParameterizedType p) {
            return Arrays.stream(p.getActualTypeArguments()).anyMatch(a -> takesInternalIds(a, seen));
        }
        if (!(type instanceof Class<?> c) || !c.getName().startsWith("com.martecyber.") || !seen.add(c)) return false;
        return Arrays.stream(c.getDeclaredFields()).filter(f -> !Modifier.isStatic(f.getModifiers())).anyMatch(f ->
            (CODED_REFERENCE.matcher(f.getName()).matches() && !f.isAnnotationPresent(ByCode.class))
                || takesInternalIds(f.getGenericType(), seen));
    }

    /** A Map or a JPA entity anywhere in the type: nothing Swagger can describe as a contract. */
    private static boolean isLoose(Type type) {
        if (type instanceof ParameterizedType p) {
            return isLoose(p.getRawType()) || Arrays.stream(p.getActualTypeArguments()).anyMatch(ApiConventionsTest::isLoose);
        }
        return type instanceof Class<?> c && (Map.class.isAssignableFrom(c) || c.isAnnotationPresent(Entity.class));
    }

    private static boolean mentions(Type type, Class<?> wanted) {
        if (type instanceof ParameterizedType p) {
            return mentions(p.getRawType(), wanted)
                || Arrays.stream(p.getActualTypeArguments()).anyMatch(a -> mentions(a, wanted));
        }
        return type == wanted;
    }
}
