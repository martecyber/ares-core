package com.martecyber.ares.dashboards;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface DashboardTemplateDefaultRepository extends JpaRepository<DashboardTemplateDefault, Long> {

    @Query("select a from DashboardTemplateDefault a, Dashboard d where d.id = a.templateId and d.level = ?1 and d.isTemplate = true")
    List<DashboardTemplateDefault> findByLevel(DashboardLevel level);

    List<DashboardTemplateDefault> findByTemplateId(Long templateId);
}
