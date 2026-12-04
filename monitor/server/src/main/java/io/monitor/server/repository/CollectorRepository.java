package io.monitor.server.repository;

import io.monitor.server.entity.CollectorEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CollectorRepository extends JpaRepository<CollectorEntity, Long> {}
