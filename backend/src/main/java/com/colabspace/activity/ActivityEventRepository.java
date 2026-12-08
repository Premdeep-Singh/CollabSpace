package com.colabspace.activity;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ActivityEventRepository extends JpaRepository<ActivityEvent, Long> {
    List<ActivityEvent> findByProjectIdOrderByCreatedAtDescIdDesc(Long projectId, Pageable pageable);
    long countByProjectId(Long projectId);
}
