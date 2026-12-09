package io.monitor.server.repository;

import io.monitor.server.entity.NotificationChannelEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationChannelRepository
    extends JpaRepository<NotificationChannelEntity, Long> {}
