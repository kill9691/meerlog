package io.monitor.server.repository;

import io.monitor.server.entity.CollectorHeartbeatEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CollectorHeartbeatRepository
    extends JpaRepository<CollectorHeartbeatEntity, Long> {}
