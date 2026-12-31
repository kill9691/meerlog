package io.monitor.server.repository;

import io.monitor.server.entity.AnalysisEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AnalysisRepository extends JpaRepository<AnalysisEntity, Long> {}
