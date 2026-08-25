package com.freetravel.modules.agent.repository;

import com.freetravel.modules.agent.domain.AgentTaskEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AgentTaskRepository extends JpaRepository<AgentTaskEntity, String> {
}
