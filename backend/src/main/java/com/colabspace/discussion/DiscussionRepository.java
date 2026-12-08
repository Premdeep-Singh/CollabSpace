package com.colabspace.discussion;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface DiscussionRepository extends JpaRepository<Discussion, Long> {

    @Query("select d from Discussion d join fetch d.author left join fetch d.concludedBy where d.project.id = :projectId order by d.updatedAt desc")
    List<Discussion> findAllByProjectIdWithAuthor(Long projectId);

    @Query("select d from Discussion d join fetch d.author left join fetch d.concludedBy where d.id = :discussionId and d.project.id = :projectId")
    Optional<Discussion> findByIdAndProjectIdWithAuthor(Long discussionId, Long projectId);

    long countByProjectIdAndStatus(Long projectId, DiscussionStatus status);
}
