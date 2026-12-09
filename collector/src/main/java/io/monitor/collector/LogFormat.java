package io.monitor.collector;

interface LogFormat {

  String name();

  LogLine read(String line);
}
