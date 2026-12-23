package com.martecyber.ares.dashboards;

import jakarta.persistence.*;

/** Declares a template as a default: a new scope of the template's level gets a copy of it. */
@Entity
@Table(name = "dashboard_template_default", schema = "ares")
public class DashboardTemplateDefault {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "template_id", nullable = false)
    private Long templateId;

    /** PROJECT templates only; null there means "project types with no default of their own". */
    @Column(name = "project_type_id")
    private Long projectTypeId;

    /** Whether this is the dashboard that opens first. */
    @Column(name = "is_primary", nullable = false)
    private boolean primary;

    protected DashboardTemplateDefault() {}

    public DashboardTemplateDefault(Long templateId, Long projectTypeId, boolean primary) {
        this.templateId = templateId;
        this.projectTypeId = projectTypeId;
        this.primary = primary;
    }

    public Long getId() { return id; }
    public Long getTemplateId() { return templateId; }
    public Long getProjectTypeId() { return projectTypeId; }
    public boolean isPrimary() { return primary; }
    public void setPrimary(boolean primary) { this.primary = primary; }
}
