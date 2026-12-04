package io.monitor.server.repository;

import io.monitor.server.entity.SettingEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SettingRepository extends JpaRepository<SettingEntity, Boolean> {}
