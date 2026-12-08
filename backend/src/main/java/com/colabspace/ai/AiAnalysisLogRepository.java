package com.colabspace.ai;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiAnalysisLogRepository extends JpaRepository<AiAnalysisLog, Long> {
    List<AiAnalysisLog> findByProjectIdOrderByCreatedAtDescIdDesc(Long projectId, Pageable pageable);
}
