package io.monitor.collector;

import java.time.Instant;

record LogEvent(Instant time, String level, String logger, String message) {}
