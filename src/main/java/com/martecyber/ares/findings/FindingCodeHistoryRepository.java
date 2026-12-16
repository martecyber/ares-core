package com.martecyber.ares.findings;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface FindingCodeHistoryRepository extends JpaRepository<FindingCodeHistory, Long> {

    @Query("SELECT h.code FROM FindingCodeHistory h WHERE h.code LIKE CONCAT(:prefix, '%')")
    List<String> findCodesStartingWith(@Param("prefix") String prefix);

    @Query("SELECT h.findingId FROM FindingCodeHistory h WHERE UPPER(h.code) = UPPER(:code) ORDER BY h.replacedAt DESC")
    List<Long> findFindingIdsByCode(@Param("code") String code);
}
