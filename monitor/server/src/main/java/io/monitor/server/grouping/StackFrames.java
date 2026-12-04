package io.monitor.server.grouping;

import java.util.List;
import java.util.regex.Pattern;

final class StackFrames {

  private static final String FRAME_PREFIX = "at ";
  private static final int MAX_FRAMES = 5;

  private static final List<String> FRAMEWORK_PACKAGES =
      List.of(
          "java.",
          "javax.",
          "jakarta.",
          "jdk.",
          "sun.",
          "com.sun.",
          "org.springframework.",
          "org.apache.",
          "org.hibernate.",
          "org.postgresql.",
          "org.aspectj.",
          "com.zaxxer.",
          "com.fasterxml.",
          "com.mysql.",
          "oracle.",
          "io.netty.",
          "io.undertow.",
          "reactor.");

  private static final Pattern LAMBDA_CLASS =
      Pattern.compile("\\$\\$Lambda(\\$\\d+)?(/0x[0-9a-fA-F]+)?");
  private static final Pattern PROXY_CLASS = Pattern.compile("\\$\\$\\w*CGLIB\\$\\$[0-9a-f]+");
  private static final Pattern LAMBDA_METHOD = Pattern.compile("lambda\\$(\\w+)\\$\\d+");
  private static final Pattern MODULE = Pattern.compile("^.*/");

  private StackFrames() {}

  static boolean isFrame(final String line) {
    return line.strip().startsWith(FRAME_PREFIX);
  }

  static List<String> mostRelevant(final List<String> lines) {
    final List<String> frames =
        lines.stream().filter(StackFrames::isFrame).map(StackFrames::normalize).toList();
    final List<String> appFrames = frames.stream().filter(StackFrames::isAppCode).toList();
    if (appFrames.isEmpty()) {
      return frames.stream().limit(MAX_FRAMES).toList();
    }
    return appFrames.stream().limit(MAX_FRAMES).toList();
  }

  private static String normalize(final String line) {
    final String call = line.strip().substring(FRAME_PREFIX.length()).split("\\(", 2)[0];
    final String withoutLambdaId = LAMBDA_CLASS.matcher(call).replaceAll("");
    final String withoutModule = MODULE.matcher(withoutLambdaId).replaceFirst("");
    final String withoutProxyId = PROXY_CLASS.matcher(withoutModule).replaceAll("");
    return LAMBDA_METHOD.matcher(withoutProxyId).replaceAll("$1");
  }

  private static boolean isAppCode(final String frame) {
    return FRAMEWORK_PACKAGES.stream().noneMatch(frame::startsWith);
  }
}
