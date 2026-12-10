package io.monitor.server.grouping;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

class PythonTracebackGroupingTest {

  private static final String ZERO_DIVISION =
      """
      Failed to create order
      Traceback (most recent call last):
        File "/usr/local/lib/python3.12/site-packages/flask/app.py", line 880, in full_dispatch
          rv = self.dispatch_request()
        File "/app/app/views.py", line 18, in post_order
          return create(body)
        File "/app/app/orders.py", line 42, in create
          total = price / qty
                  ~~~~~~^~~~~
        File "/usr/local/lib/python3.12/decimal.py", line 7, in __truediv__
          raise ZeroDivisionError
      ZeroDivisionError: division by zero
      """;

  private static final String CHAINED =
      """
      Order sync failed
      Traceback (most recent call last):
        File "/app/app/orders.py", line 42, in create
          total = price / qty
      ZeroDivisionError: division by zero

      During handling of the above exception, another exception occurred:

      Traceback (most recent call last):
        File "/app/app/views.py", line 20, in post_order
          raise app.errors.OrderError("order 7 failed") from e
      app.errors.OrderError: order 7 failed
      """;

  private static final String STRUCTLOG_JSON =
      "Failed\nTraceback (most recent call last):\n"
          + "  File \"/app/app/orders.py\", line 42, in create\n"
          + "ZeroDivisionError: division by zero";

  private static String fingerprint(final String message) {
    return ErrorGrouper.group(message).fingerprint();
  }

  @Test
  void 제목은_예외_줄이고_위치는_가장_안쪽_앱_코드다() {
    final ErrorGroup group = ErrorGrouper.group(ZERO_DIVISION);
    assertEquals("ZeroDivisionError: division by zero", group.title());
    assertEquals("app/orders.py:create", group.location());
  }

  @Test
  void 줄_번호와_메시지와_배포_경로가_달라도_같은_에러다() {
    final String other =
        ZERO_DIVISION
            .replace("line 42", "line 57")
            .replace("division by zero", "float division by zero")
            .replace("Failed to create order", "Failed to create order 12")
            .replace("/app/app/", "/srv/web/releases/3/app/")
            .replace("/usr/local/lib/python3.12/", "/opt/venv/lib/python3.11/");
    assertEquals(fingerprint(ZERO_DIVISION), fingerprint(other));
  }

  @Test
  void 예외_종류나_앱_함수가_다르면_다른_에러다() {
    assertNotEquals(
        fingerprint(ZERO_DIVISION),
        fingerprint(ZERO_DIVISION.replace("ZeroDivisionError:", "ValueError:")));
    assertNotEquals(
        fingerprint(ZERO_DIVISION), fingerprint(ZERO_DIVISION.replace("in create", "in update")));
  }

  @Test
  void 라이브러리_프레임은_무시한다() {
    final String other = ZERO_DIVISION.replace("in full_dispatch", "in dispatch");
    assertEquals(fingerprint(ZERO_DIVISION), fingerprint(other));
  }

  @Test
  void 연쇄_예외는_마지막_예외로_묶는다() {
    final ErrorGroup group = ErrorGrouper.group(CHAINED);
    assertEquals("app.errors.OrderError: order 7 failed", group.title());
    assertEquals("app/views.py:post_order", group.location());
  }

  @Test
  void JSON으로_온_traceback도_같은_방식이다() {
    final ErrorGroup group = ErrorGrouper.group(STRUCTLOG_JSON);
    assertEquals("ZeroDivisionError: division by zero", group.title());
    assertEquals("app/orders.py:create", group.location());
  }

  @Test
  void 앱_프레임이_없으면_가장_안쪽_프레임이다() {
    final String message =
        """
        Traceback (most recent call last):
          File "/usr/lib/python3.12/json/__init__.py", line 346, in loads
          File "C:\\Python312\\Lib\\json\\decoder.py", line 337, in decode
        json.decoder.JSONDecodeError: Expecting value: line 1 column 1 (char 0)
        """;
    final ErrorGroup group = ErrorGrouper.group(message);
    assertEquals("json/decoder.py:decode", group.location());
    assertEquals(
        "json.decoder.JSONDecodeError: Expecting value: line 1 column 1 (char 0)", group.title());
  }

  @Test
  void 함수_이름_없는_프레임의_위치는_경로만이다() {
    final String message =
        "Traceback (most recent call last):\n"
            + "  File \"/app/app/tasks.py\", line 3\n"
            + "SyntaxError: invalid syntax";
    assertEquals("app/tasks.py", ErrorGrouper.group(message).location());
  }

  @Test
  void 메시지_없는_예외_줄도_인식한다() {
    final String message =
        "Traceback (most recent call last):\n"
            + "  File \"C:\\work\\shop\\app\\tasks.py\", line 3, in run\n"
            + "StopIteration";
    final ErrorGroup group = ErrorGrouper.group(message);
    assertEquals("StopIteration", group.title());
    assertEquals("app/tasks.py:run", group.location());
  }
}
