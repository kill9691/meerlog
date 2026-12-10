package io.monitor.server.logformat;

import java.time.Instant;

public record ParsedLogLine(Instant time, String level, String logger, String message) {}
