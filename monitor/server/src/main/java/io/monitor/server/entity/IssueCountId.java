package io.monitor.server.entity;

import java.io.Serializable;
import java.time.Instant;

public record IssueCountId(Long issueId, Instant bucketAt) implements Serializable {}
