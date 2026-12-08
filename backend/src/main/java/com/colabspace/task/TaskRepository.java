package com.colabspace.task;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TaskRepository extends JpaRepository<Task, Long> {

    @Query("select t from Task t left join fetch t.assignee join fetch t.createdBy where t.project.id = :projectId order by t.updatedAt desc")
    List<Task> findAllByProjectIdWithUsers(Long projectId);

    @Query("select t from Task t left join fetch t.assignee join fetch t.createdBy where t.id = :taskId and t.project.id = :projectId")
    Optional<Task> findByIdAndProjectIdWithUsers(Long taskId, Long projectId);

    long countByProjectIdAndStatus(Long projectId, TaskStatus status);

    @Query("select count(t) from Task t where t.project.id = :projectId and t.status <> com.colabspace.task.TaskStatus.DONE and t.dueDate is not null and t.dueDate < :now")
    long countOverdueByProjectId(Long projectId, Instant now);
}
