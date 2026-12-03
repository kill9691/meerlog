package io.monitor.collector;

import java.util.List;

record LogBatch(String host, String app, List<LogEvent> logs) {}
