package com.freetravel.modules.agent.repository;

import com.freetravel.modules.agent.domain.AgentTraceEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AgentTraceEventRepository extends JpaRepository<AgentTraceEventEntity, Long> {

    List<AgentTraceEventEntity> findByTaskIdOrderByCreatedAtAsc(String taskId);
}
