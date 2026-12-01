package com.martecyber.ares.detections;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DetectionRemoteRefRepository extends JpaRepository<DetectionRemoteRef, Long> {

    List<DetectionRemoteRef> findByDetectionId(Long detectionId);

    Optional<DetectionRemoteRef> findByDetectionIdAndIntegrationId(Long detectionId, Long integrationId);

    /** Scoped by project: one integration can feed several projects with the same remote ids. */
    @Query("""
        select r.detectionId from DetectionRemoteRef r, Detection d
        where d.id = r.detectionId and d.projectId = :projectId
          and r.integrationId = :integrationId and r.externalId = :externalId
        order by r.updatedAt desc
        """)
    List<Long> findDetectionIds(@Param("projectId") Long projectId,
                                @Param("integrationId") Long integrationId,
                                @Param("externalId") String externalId);
}
