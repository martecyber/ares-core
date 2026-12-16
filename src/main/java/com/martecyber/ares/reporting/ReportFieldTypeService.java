package com.martecyber.ares.reporting;

import com.martecyber.ares.common.NotFoundException;
import com.martecyber.ares.reporting.dto.ReportFieldTypeDto;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

@Service
public class ReportFieldTypeService {

    private final ReportFieldTypeRepository repo;
    private final ReportFieldTemplateRepository templateRepo;

    public ReportFieldTypeService(ReportFieldTypeRepository repo,
                                   ReportFieldTemplateRepository templateRepo) {
        this.repo = repo;
        this.templateRepo = templateRepo;
    }

    public List<ReportFieldTypeDto> listAll() {
        return repo.findAllByOrderBySortOrderAscLabelAsc().stream()
            .map(t -> ReportFieldTypeDto.from(t, templateRepo.findByFieldTypeIdOrderByIsDefaultDescNameAsc(t.getId())))
            .toList();
    }

    public ReportFieldTypeDto get(Long id) {
        return toDto(repo.findById(id).orElseThrow(() -> NotFoundException.of("report_field_type", id)));
    }

    @Transactional
    public ReportFieldTypeDto create(NewReportFieldTypeRequest body) {
        OffsetDateTime now = OffsetDateTime.now();
        ReportFieldType t = new ReportFieldType();
        t.setName(body.name());
        t.setLabel(body.label());
        t.setDescription(body.description());
        t.setSortOrder(body.sortOrder() != null ? body.sortOrder() : 0);
        t.setRequired(Boolean.TRUE.equals(body.required()));
        t.setCreatedAt(now);
        t.setUpdatedAt(now);
        return toDto(repo.save(t));
    }

    @Transactional
    public ReportFieldTypeDto update(Long id, ReportFieldTypeUpdateRequest body) {
        ReportFieldType t = repo.findById(id).orElseThrow(() -> NotFoundException.of("report_field_type", id));
        if (body.label() != null) t.setLabel(body.label());
        if (body.description() != null) t.setDescription(body.description().isNull() ? null : body.description().asText());
        if (body.sortOrder() != null) t.setSortOrder(body.sortOrder());
        if (body.required() != null) t.setRequired(body.required());
        t.setUpdatedAt(OffsetDateTime.now());
        return toDto(repo.save(t));
    }

    @Transactional
    public void delete(Long id) {
        if (!repo.existsById(id)) throw NotFoundException.of("report_field_type", id);
        repo.deleteById(id);
    }

    // ── Field templates ───────────────────────────────────────────────────────

    @Transactional
    public ReportFieldTypeDto.FieldTemplateDto createTemplate(Long typeId, NewFieldTemplateRequest body) {
        if (!repo.existsById(typeId)) throw NotFoundException.of("report_field_type", typeId);
        OffsetDateTime now = OffsetDateTime.now();
        ReportFieldTemplate t = new ReportFieldTemplate();
        t.setFieldTypeId(typeId);
        t.setName(body.name());
        t.setContent(body.content());
        t.setDefault(Boolean.TRUE.equals(body.isDefault()));
        t.setCreatedAt(now);
        t.setUpdatedAt(now);
        if (t.isDefault()) templateRepo.clearOtherDefaults(typeId, -1L);
        templateRepo.save(t);
        if (t.isDefault()) templateRepo.clearOtherDefaults(typeId, t.getId());
        return ReportFieldTypeDto.FieldTemplateDto.from(t);
    }

    @Transactional
    public ReportFieldTypeDto.FieldTemplateDto updateTemplate(Long typeId, Long tplId, FieldTemplateUpdateRequest body) {
        ReportFieldTemplate t = templateRepo.findById(tplId)
            .orElseThrow(() -> NotFoundException.of("report_field_template", tplId));
        if (!t.getFieldTypeId().equals(typeId)) throw new IllegalArgumentException("Template does not belong to this field type");
        if (body.name() != null) t.setName(body.name());
        if (body.content() != null) t.setContent(body.content());
        if (body.isDefault() != null) {
            t.setDefault(body.isDefault());
            if (t.isDefault()) templateRepo.clearOtherDefaults(typeId, tplId);
        }
        t.setUpdatedAt(OffsetDateTime.now());
        return ReportFieldTypeDto.FieldTemplateDto.from(templateRepo.save(t));
    }

    @Transactional
    public void deleteTemplate(Long typeId, Long tplId) {
        ReportFieldTemplate t = templateRepo.findById(tplId)
            .orElseThrow(() -> NotFoundException.of("report_field_template", tplId));
        if (!t.getFieldTypeId().equals(typeId)) throw new IllegalArgumentException("Template does not belong to this field type");
        templateRepo.deleteById(tplId);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private ReportFieldTypeDto toDto(ReportFieldType t) {
        return ReportFieldTypeDto.from(t, templateRepo.findByFieldTypeIdOrderByIsDefaultDescNameAsc(t.getId()));
    }

    private static String str(Map<String, Object> m, String key) {
        Object v = m.get(key);
        return v instanceof String s ? s : null;
    }
}
