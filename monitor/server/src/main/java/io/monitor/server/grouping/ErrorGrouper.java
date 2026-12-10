package io.monitor.server.grouping;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ErrorGrouper {

  private static final int MAX_TITLE_CHARS = 500;
  private static final String UNTITLED = "(내용 없음)";

  private static final Pattern EXCEPTION_LINE =
      Pattern.compile("^(?<type>[\\w$.]++)(?::.*)?$");
  private static final String PACKAGE_SEPARATOR = ".";
  private static final String EMPTY_SEGMENT = "..";
  private static final String EMPTY_FUNCTION_SUFFIX = ":";
  private static final Pattern CHANGING_VALUE =
      Pattern.compile(
          "[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}|\\b[0-9a-fA-F]{8,}\\b|\\d+");

  private ErrorGrouper() {}

  public static ErrorGroup group(final String message) {
    final List<String> lines = message.lines().toList();
    return PythonTraceback.parse(lines)
        .map(traceback -> groupPython(message, lines, traceback))
        .or(() -> PhpStack.parse(lines).map(stack -> groupPhp(message, lines, stack)))
        .or(() -> NodeStack.parse(lines).map(stack -> groupNode(message, lines, stack)))
        .orElseGet(() -> groupJava(message, lines));
  }

  private static ErrorGroup groupJava(final String message, final List<String> lines) {
    final List<String> frames = StackFrames.mostRelevant(lines);
    final Optional<Matcher> exception = findException(lines);
    final String type = exception.map(line -> line.group("type")).orElse("");
    final String title = exception.map(Matcher::group).orElseGet(() -> firstReadableLine(lines));
    return toGroup(message, type, title, frames);
  }

  private static ErrorGroup groupPython(
      final String message, final List<String> lines, final PythonTraceback traceback) {
    final String title = traceback.exceptionLine().orElseGet(() -> firstReadableLine(lines));
    return toGroup(message, traceback.type(), title, traceback.frames());
  }

  private static ErrorGroup groupPhp(
      final String message, final List<String> lines, final PhpStack stack) {
    final String title = stack.title().orElseGet(() -> firstReadableLine(lines));
    return toGroup(message, stack.type(), title, stack.frames());
  }

  private static ErrorGroup groupNode(
      final String message, final List<String> lines, final NodeStack stack) {
    final String title = stack.exceptionLine().orElseGet(() -> firstReadableLine(lines));
    return toGroup(message, stack.type(), title, stack.frames());
  }

  private static ErrorGroup toGroup(
      final String message, final String type, final String title, final List<String> frames) {
    return new ErrorGroup(
        sha256(type + "\n" + signature(message, frames)),
        title.substring(0, Math.min(title.length(), MAX_TITLE_CHARS)),
        frames.stream().findFirst().map(ErrorGrouper::withoutEmptyFunction).orElse(null));
  }

  private static String withoutEmptyFunction(final String frame) {
    if (frame.endsWith(EMPTY_FUNCTION_SUFFIX)) {
      return frame.substring(0, frame.length() - EMPTY_FUNCTION_SUFFIX.length());
    }
    return frame;
  }

  private static Optional<Matcher> findException(final List<String> lines) {
    return lines.stream()
        .skip(1)
        .takeWhile(line -> !StackFrames.isFrame(line))
        .map(EXCEPTION_LINE::matcher)
        .filter(Matcher::matches)
        .filter(line -> isQualifiedName(line.group("type")))
        .findFirst();
  }

  private static boolean isQualifiedName(final String type) {
    return type.contains(PACKAGE_SEPARATOR)
        && !type.startsWith(PACKAGE_SEPARATOR)
        && !type.endsWith(PACKAGE_SEPARATOR)
        && !type.contains(EMPTY_SEGMENT);
  }

  private static String signature(final String message, final List<String> frames) {
    if (frames.isEmpty()) {
      return CHANGING_VALUE.matcher(message).replaceAll("?");
    }
    return String.join("\n", frames);
  }

  private static String firstReadableLine(final List<String> lines) {
    return lines.stream()
        .map(String::strip)
        .filter(line -> line.codePoints().anyMatch(Character::isLetterOrDigit))
        .findFirst()
        .orElse(UNTITLED);
  }

  private static String sha256(final String text) {
    try {
      final MessageDigest digest = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(digest.digest(text.getBytes(StandardCharsets.UTF_8)));
    } catch (final NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
