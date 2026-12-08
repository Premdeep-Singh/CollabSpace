package com.colabspace.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RepositoryLinkRepository extends JpaRepository<RepositoryLink, Long> {
    List<RepositoryLink> findAllByProjectIdOrderByCreatedAtDesc(Long projectId);
    Optional<RepositoryLink> findByIdAndProjectId(Long id, Long projectId);
    Optional<RepositoryLink> findByProjectIdAndRepoOwnerIgnoreCaseAndRepoNameIgnoreCase(Long projectId, String owner, String name);
    boolean existsByProjectIdAndRepoOwnerIgnoreCaseAndRepoNameIgnoreCase(Long projectId, String owner, String name);
}
