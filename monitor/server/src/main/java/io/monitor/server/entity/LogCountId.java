package io.monitor.server.entity;

import java.io.Serializable;
import java.time.Instant;

public record LogCountId(Instant bucketAt, String app, String level) implements Serializable {}
