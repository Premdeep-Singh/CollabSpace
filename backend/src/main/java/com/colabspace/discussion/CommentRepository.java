package com.colabspace.discussion;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    @Query("select c from Comment c join fetch c.author where c.discussion.id = :discussionId order by c.createdAt asc")
    List<Comment> findAllByDiscussionIdWithAuthor(Long discussionId);

    long countByDiscussionId(Long discussionId);
}
