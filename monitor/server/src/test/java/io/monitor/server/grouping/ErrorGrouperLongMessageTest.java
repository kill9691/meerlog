package io.monitor.server.grouping;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ErrorGrouperLongMessageTest {

  private static final int MESSAGE_CHARS = 100_000;
  private static final Duration LIMIT = Duration.ofMillis(500);

  private static String repeat(final String head, final String unit, final String tail) {
    return head + unit.repeat((MESSAGE_CHARS - head.length()) / unit.length()) + tail;
  }

  private static Stream<Arguments> longMessages() {
    return Stream.of(
        Arguments.of("php converted", repeat("Error: ", "x in ", "")),
        Arguments.of("php monolog", repeat("[object] (X(code: 0): ", "y at ", "")),
        Arguments.of("php uncaught", repeat("Uncaught X: ", "z in ", "")),
        Arguments.of("php uncaught repeated", repeat("", "Uncaught X: ", "")),
        Arguments.of("php frame", repeat("Stack trace:\n#0 ", "a(1): b(", "")),
        Arguments.of("node frame", repeat("Error: x\n    at ", "f (", "/a.js:1:2)")),
        Arguments.of("node bare frame", repeat("Error: x\n    at ", "a:1", ":2")),
        Arguments.of("java exception", repeat("Failed\n", "a.", "b: boom")),
        Arguments.of("java frame", repeat("Failed\njava.lang.X: y\n\tat ", "a$b.", "c(A.java:1)")),
        Arguments.of(
            "python frame",
            repeat(
                "Traceback (most recent call last):\n  File \"",
                "a",
                "\", line 1, in f\nValueError: x")),
        Arguments.of(
            "php long query exception",
            repeat(
                "[object] (X(code: 0): SQL: in (",
                "1, ",
                ") at /var/www/app/Db.php:9)\n[stacktrace]\n#0 /var/www/app/A.php(3): f()")),
        Arguments.of("php long frame", repeat("Stack trace:\n#0 /a.php(1): ", "f(", ")")),
        Arguments.of("node many parens", repeat("Error: x\n    at ", "f (", "x")),
        Arguments.of("many short lines", repeat("Error: x\n", "    at f (/a.js:1:2)\n", "")),
        Arguments.of("digits", repeat("Failed ", "12345 ", "")));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("longMessages")
  void 긴_메시지도_빨리_묶는다(final String name, final String message) {
    ErrorGrouper.group(message);
    final long started = System.nanoTime();
    ErrorGrouper.group(message);
    final Duration took = Duration.ofNanos(System.nanoTime() - started);
    System.out.println("grouping " + name + ": " + took.toMillis() + "ms");
    assertTrue(took.compareTo(LIMIT) < 0, name + " took " + took.toMillis() + "ms");
  }
}
