package com.martecyber.ares.common.web;

import com.martecyber.ares.affections.Affection;
import com.martecyber.ares.affections.AffectionRepository;
import com.martecyber.ares.assets.Asset;
import com.martecyber.ares.assets.AssetRepository;
import com.martecyber.ares.common.EntityCodes;
import com.martecyber.ares.common.NotFoundException;
import com.martecyber.ares.findings.Finding;
import com.martecyber.ares.findings.FindingCodeHistoryRepository;
import com.martecyber.ares.findings.FindingRepository;
import com.martecyber.ares.organizations.Organization;
import com.martecyber.ares.organizations.OrganizationRepository;
import com.martecyber.ares.projects.Project;
import com.martecyber.ares.projects.ProjectRepository;
import com.martecyber.ares.users.OrgScopeService;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** The canonical path of findings, affections and assets, both ways. */
@Component
public class EntityPaths {

    private final OrganizationRepository organizations;
    private final ProjectRepository projects;
    private final FindingRepository findings;
    private final FindingCodeHistoryRepository findingHistory;
    private final AffectionRepository affections;
    private final AssetRepository assets;
    private final OrgScopeService orgScope;

    public EntityPaths(OrganizationRepository organizations, ProjectRepository projects, FindingRepository findings,
                       FindingCodeHistoryRepository findingHistory, AffectionRepository affections,
                       AssetRepository assets, OrgScopeService orgScope) {
        this.organizations = organizations;
        this.projects = projects;
        this.findings = findings;
        this.findingHistory = findingHistory;
        this.affections = affections;
        this.assets = assets;
        this.orgScope = orgScope;
    }

    /** The reference used in paths: the code without what the parent already says. */
    static String ref(String code, String parentCode, Long id) {
        if (code == null) return String.valueOf(id);
        String lower = code.toLowerCase(Locale.ROOT);
        String prefix = parentCode == null ? "" : parentCode.toLowerCase(Locale.ROOT) + "-";
        return !prefix.isEmpty() && lower.startsWith(prefix) ? lower.substring(prefix.length()) : lower;
    }

    Optional<Finding> finding(Project project, String ref) {
        Optional<Finding> found = Optional.empty();
        if (project.getCode() != null) found = findings.findByCodeIgnoreCase(project.getCode() + "-" + ref);
        found = found.or(() -> findings.findByCodeIgnoreCase(ref));
        if (found.isEmpty()) {
            found = byId(ref).flatMap(findings::findById).filter(f -> f.getCode() == null);
        }
        return found.filter(f -> project.getId().equals(f.getProjectId()));
    }

    /** The finding that used to be addressed by {@code ref}. */
    Optional<Finding> findingPreviouslyAt(Project project, String ref) {
        if (project.getCode() == null) return Optional.empty();
        return findingHistory.findFindingIdsByCode(project.getCode() + "-" + ref).stream().findFirst()
            .flatMap(findings::findById)
            .filter(f -> project.getId().equals(f.getProjectId()));
    }

    Optional<Affection> affection(Finding finding, String ref) {
        return affections.findByCodeIgnoreCase(finding.getCode() + "-" + ref)
            .or(() -> affections.findByCodeIgnoreCase(ref))
            .or(() -> byId(ref).flatMap(affections::findById).filter(a -> a.getCode() == null))
            .filter(a -> finding.getId().equals(a.getFindingId()));
    }

    Optional<Asset> asset(Organization organization, String ref) {
        Long orgId = organization.getId();
        return assets.findFirstByOrganizationIdAndCodeIgnoreCase(orgId,
                EntityCodes.orgPrefix(organization.getSlug()) + "-" + ref)
            .or(() -> assets.findFirstByOrganizationIdAndCodeIgnoreCase(orgId, ref))
            .or(() -> byId(ref).flatMap(assets::findById)
                .filter(a -> a.getCode() == null && orgId.equals(a.getOrganizationId())));
    }

    /** Resources without a code are addressed by their numeric id. */
    private static Optional<Long> byId(String ref) {
        return ref.matches("[0-9]{1,18}") ? Optional.of(Long.parseLong(ref)) : Optional.empty();
    }

    /** The id behind a complete code, among the organizations the caller can see. */
    Optional<Long> idByCode(QueryRef.Kind kind, String code) {
        Set<Long> accessible = orgScope.accessibleOrgIds(SecurityContextHolder.getContext().getAuthentication());
        java.util.function.Predicate<Long> visible = orgId -> accessible == null || accessible.contains(orgId);
        return switch (kind) {
            case ORGANIZATION -> organizations.findBySlugIgnoreCase(code)
                .map(Organization::getId).filter(visible);
            case PROJECT -> projects.findByCodeIgnoreCase(code)
                .or(() -> byId(code).flatMap(projects::findById).filter(p -> p.getCode() == null))
                .filter(p -> visible.test(p.getOrganizationId())).map(Project::getId);
            case FINDING -> findings.findByCodeIgnoreCase(code)
                .or(() -> byId(code).flatMap(findings::findById).filter(f -> f.getCode() == null))
                .filter(f -> projects.findById(f.getProjectId()).map(p -> visible.test(p.getOrganizationId())).orElse(false))
                .map(Finding::getId);
            // asset codes are unique per organization; chosen ones may repeat across them
            case ASSET -> {
                var matches = assets.findByCodeIgnoreCase(code).stream()
                    .filter(a -> visible.test(a.getOrganizationId())).map(Asset::getId).toList();
                if (matches.size() > 1) throw new IllegalArgumentException("Asset code '" + code + "' exists in several organizations");
                yield matches.stream().findFirst()
                    .or(() -> byId(code).flatMap(assets::findById)
                        .filter(a -> a.getCode() == null && visible.test(a.getOrganizationId())).map(Asset::getId));
            }
        };
    }

    /** The code of a resource the caller can already see, as queries spell it. */
    String codeOf(String kind, Long id) {
        String code = switch (kind) {
            case "findings" -> findings.findById(id).map(Finding::getCode).orElse(null);
            case "affections" -> affections.findById(id).map(Affection::getCode).orElse(null);
            case "assets" -> assets.findById(id).map(Asset::getCode).orElse(null);
            default -> null;
        };
        return code != null ? code : String.valueOf(id);
    }

    /** The id behind a code relative to its organization, as the UI writes it in its own routes. */
    public Long idOf(String kind, String slug, String project, String ref) {
        Organization organization = organizations.findBySlugIgnoreCase(slug)
            .orElseThrow(() -> new NotFoundException("Organization '" + slug + "' not found"));
        visible(organization.getId(), "organization", organization.getId());
        String code = EntityCodes.orgPrefix(organization.getSlug()) + "-" + ref;
        // in a project page the reference may be relative to that project
        String inProject = project == null ? code : EntityCodes.orgPrefix(organization.getSlug()) + "-" + project + "-" + ref;
        Optional<Long> id = switch (kind) {
            case "findings" -> findings.findByCodeIgnoreCase(inProject)
                .or(() -> findings.findByCodeIgnoreCase(code))
                .or(() -> findings.findByCodeIgnoreCase(ref))
                .map(Finding::getId)
                .or(() -> findingHistory.findFindingIdsByCode(inProject).stream().findFirst())
                .or(() -> findingHistory.findFindingIdsByCode(code).stream().findFirst())
                // a finding without code is addressed by its id
                .or(() -> byId(ref).flatMap(findings::findById).filter(f -> f.getCode() == null).map(Finding::getId));
            case "assets" -> asset(organization, ref).map(Asset::getId);
            default -> Optional.empty();
        };
        return id.orElseThrow(() -> new NotFoundException("'" + ref + "' not found"));
    }

    /** Path under /api/v1 of a resource known only by id; 404 when the caller cannot see it. */
    public String pathOf(String kind, Long id) {
        return switch (kind) {
            case "findings" -> findingPath(findings.findById(id).orElseThrow(() -> NotFoundException.of("finding", id)));
            case "affections" -> {
                Affection a = affections.findById(id).orElseThrow(() -> NotFoundException.of("affection", id));
                Finding f = findings.findById(a.getFindingId()).orElseThrow(() -> NotFoundException.of("affection", id));
                yield findingPath(f) + "/affections/" + ref(a.getCode(), f.getCode(), a.getId());
            }
            case "assets" -> {
                Asset a = assets.findById(id).orElseThrow(() -> NotFoundException.of("asset", id));
                Organization o = visible(a.getOrganizationId(), "asset", id);
                yield "/organizations/" + o.getSlug() + "/assets/"
                    + ref(a.getCode(), EntityCodes.orgPrefix(o.getSlug()), a.getId());
            }
            default -> throw new NotFoundException("Unknown kind '" + kind + "'");
        };
    }

    private String findingPath(Finding f) {
        Project p = projects.findById(f.getProjectId()).orElseThrow(() -> NotFoundException.of("finding", f.getId()));
        Organization o = visible(p.getOrganizationId(), "finding", f.getId());
        return "/organizations/" + o.getSlug()
            + "/projects/" + ref(p.getCode(), EntityCodes.orgPrefix(o.getSlug()), p.getId())
            + "/findings/" + ref(f.getCode(), p.getCode(), f.getId());
    }

    private Organization visible(Long orgId, String what, Long id) {
        Set<Long> accessible = orgScope.accessibleOrgIds(SecurityContextHolder.getContext().getAuthentication());
        if (accessible != null && !accessible.contains(orgId)) throw NotFoundException.of(what, id);
        return organizations.findById(orgId).orElseThrow(() -> NotFoundException.of(what, id));
    }
}
