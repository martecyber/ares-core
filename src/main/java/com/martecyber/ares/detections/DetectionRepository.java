package com.martecyber.ares.detections;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DetectionRepository extends JpaRepository<Detection, Long>, JpaSpecificationExecutor<Detection> {

    /** Used by import rollback to check whether an asset can be safely deleted — i.e. no
     *  live detection (from this or any other import) still points to it. */
    @Query("SELECT d.id FROM Detection d WHERE d.assetId = :assetId")
    java.util.List<Long> findIdsByAssetId(@Param("assetId") Long assetId);

    /** Idempotency lookup for externally-ingested detections (e.g. Caido findings). */
    java.util.Optional<Detection> findFirstByProjectIdAndSourceTypeAndSourceTemplateId(
            Long projectId, String sourceType, String sourceTemplateId);

    /** All detections in a project — used to backfill DetectionIterationStat from history. */
    java.util.List<Detection> findByProjectId(Long projectId);

    /** Detections with at least one recorded DetectionIterationStat row whose label falls in
     *  [fromLabel, toLabel] (inclusive) — Detection itself has no iteration column, only its
     *  per-transition stat rows do. Used by report generation to scope the "detections" template
     *  data to the same iteration window as the report's already-pinned findings. */
    @Query("""
           SELECT DISTINCT d FROM Detection d
           WHERE d.projectId = :projectId
             AND d.id IN (
               SELECT s.detectionId FROM DetectionIterationStat s
               WHERE s.projectId = :projectId
                 AND s.iterationLabel >= :fromLabel AND s.iterationLabel <= :toLabel
             )
           ORDER BY d.createdAt ASC
           """)
    java.util.List<Detection> findByProjectAndIterationLabelRange(
        @Param("projectId") Long projectId,
        @Param("fromLabel") String fromLabel,
        @Param("toLabel") String toLabel);

    /** {@code orgIds}, when non-null, restricts results to a caller-accessible set of orgs
     *  (non-admin callers who didn't supply an explicit projectId). */
    @Query("""
           SELECT d FROM Detection d
           JOIN com.martecyber.ares.projects.Project p ON p.id = d.projectId
           WHERE
           (:projectId IS NULL OR d.projectId = :projectId) AND
           (:orgIds IS NULL OR p.organizationId IN :orgIds) AND
           (:noAssetFilter = true OR d.assetId IN :assetIds
               OR EXISTS (SELECT 1 FROM com.martecyber.ares.detections.DetectionAffectedAsset a
                          WHERE a.detectionId = d.id AND a.assetId IN :assetIds)) AND
           (:noSeverityFilter = true OR d.severity IN :severities) AND
           (:noStatusFilter = true OR d.status IN :statuses) AND
           (:noSourceFilter = true OR d.sourceType IN :sources) AND
           (:q IS NULL OR LOWER(d.title) LIKE :qLike
               OR (d.description IS NOT NULL AND LOWER(d.description) LIKE :qLike)
               OR (d.sourceTemplateId IS NOT NULL AND LOWER(d.sourceTemplateId) LIKE :qLike))
           """)
    Page<Detection> filter(@Param("projectId") Long projectId,
                           @Param("orgIds") java.util.Collection<Long> orgIds,
                           @Param("noAssetFilter") boolean noAssetFilter,
                           @Param("assetIds") java.util.List<Long> assetIds,
                           @Param("noSeverityFilter") boolean noSeverityFilter,
                           @Param("severities") java.util.List<String> severities,
                           @Param("noStatusFilter") boolean noStatusFilter,
                           @Param("statuses") java.util.List<String> statuses,
                           @Param("noSourceFilter") boolean noSourceFilter,
                           @Param("sources") java.util.List<String> sources,
                           @Param("q") String q,
                           @Param("qLike") String qLike,
                           Pageable pageable);

    @Query(value = "SELECT EXISTS (SELECT 1 FROM ares.affection_detection WHERE detection_id = :detectionId)",
           nativeQuery = true)
    boolean isLinkedToAffection(@Param("detectionId") Long detectionId);

    // ── Moving a detection to another asset (host → service) ─────────────────────
    // An affection records where its detections were found (detected_at) and which asset each
    // of those affects. When a detection is re-pointed, those links follow it; the old
    // detected_at stays only while another detection of the same affection is still there.

    @Modifying(flushAutomatically = true)
    @Query(value = """
        INSERT INTO ares.affection_asset (affection_id, asset_id, role, observed_at, status)
        SELECT old.affection_id, :newAssetId, 'detected_at', old.observed_at, NULL
        FROM ares.affection_asset old
        JOIN ares.affection_detection ad ON ad.affection_id = old.affection_id AND ad.detection_id = :detectionId
        WHERE old.asset_id = :oldAssetId AND old.role = 'detected_at'
        ON CONFLICT DO NOTHING
        """, nativeQuery = true)
    int copyDetectedAtLinks(@Param("detectionId") Long detectionId,
                            @Param("oldAssetId") Long oldAssetId, @Param("newAssetId") Long newAssetId);

    @Modifying
    @Query(value = """
        INSERT INTO ares.affection_affects_link (affection_id, detected_asset_id, affects_asset_id)
        SELECT l.affection_id, :newAssetId, l.affects_asset_id
        FROM ares.affection_affects_link l
        JOIN ares.affection_detection ad ON ad.affection_id = l.affection_id AND ad.detection_id = :detectionId
        WHERE l.detected_asset_id = :oldAssetId
        ON CONFLICT DO NOTHING
        """, nativeQuery = true)
    int copyAffectsLinks(@Param("detectionId") Long detectionId,
                         @Param("oldAssetId") Long oldAssetId, @Param("newAssetId") Long newAssetId);

    /** Drops the old affects links of the affections this detection belongs to, except where
     *  another detection of that affection is still detected at the old asset. */
    @Modifying
    @Query(value = """
        DELETE FROM ares.affection_affects_link l
        USING ares.affection_detection ad
        WHERE ad.detection_id = :detectionId AND l.affection_id = ad.affection_id
          AND l.detected_asset_id = :oldAssetId
          AND NOT EXISTS (SELECT 1 FROM ares.affection_detection ad2
                          JOIN ares.detection d2 ON d2.id = ad2.detection_id
                          WHERE ad2.affection_id = l.affection_id AND ad2.detection_id <> :detectionId
                            AND d2.asset_id = :oldAssetId)
        """, nativeQuery = true)
    int dropOldAffectsLinks(@Param("detectionId") Long detectionId, @Param("oldAssetId") Long oldAssetId);

    @Modifying
    @Query(value = """
        DELETE FROM ares.affection_asset aa
        USING ares.affection_detection ad
        WHERE ad.detection_id = :detectionId AND aa.affection_id = ad.affection_id
          AND aa.asset_id = :oldAssetId AND aa.role = 'detected_at'
          AND NOT EXISTS (SELECT 1 FROM ares.affection_detection ad2
                          JOIN ares.detection d2 ON d2.id = ad2.detection_id
                          WHERE ad2.affection_id = aa.affection_id AND ad2.detection_id <> :detectionId
                            AND d2.asset_id = :oldAssetId)
        """, nativeQuery = true)
    int dropOldDetectedAtLinks(@Param("detectionId") Long detectionId, @Param("oldAssetId") Long oldAssetId);

    @Query("SELECT DISTINCT d.sourceType FROM Detection d WHERE d.projectId = :engId AND d.sourceType IS NOT NULL")
    java.util.List<String> findDistinctSources(@Param("engId") Long engId);

    @Query("SELECT DISTINCT d.assetId FROM Detection d WHERE d.projectId = :engId AND d.assetId IS NOT NULL")
    java.util.List<Long> findDistinctAssetIds(@Param("engId") Long engId);

    java.util.Optional<Detection> findByProjectIdAndDedupHash(Long projectId, String dedupHash);

    @Query("SELECT DISTINCT d FROM Detection d LEFT JOIN FETCH d.references WHERE d.id = :id")
    java.util.Optional<Detection> findByIdWithReferences(@Param("id") Long id);

    @org.springframework.data.jpa.repository.Modifying
    @Query("UPDATE Detection d SET d.assetId = :newId WHERE d.assetId = :oldId")
    void reassignAsset(@Param("oldId") Long oldId, @Param("newId") Long newId);

    @org.springframework.data.jpa.repository.Modifying
    @Query("DELETE FROM Detection d WHERE d.assetId IN :assetIds")
    void deleteByAssetIdIn(@Param("assetIds") java.util.Collection<Long> assetIds);

    java.util.List<Detection> findByProjectIdAndSourceTypeAndAssetIdAndTitle(
        Long projectId, String sourceType, Long assetId, String title);
}
