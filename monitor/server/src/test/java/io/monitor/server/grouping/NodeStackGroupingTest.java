package io.monitor.server.grouping;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

class NodeStackGroupingTest {

  private static final String PINO =
      """
      Failed to create order 12
      TypeError: Cannot read properties of undefined (reading 'id')
          at OrderService.create (/app/src/orders/service.js:42:17)
          at async Router.handle (/app/node_modules/express/lib/router/index.js:284:9)
          at async Server.<anonymous> (/app/src/server.js:18:5)
          at process.processTicksAndRejections (node:internal/process/task_queues:105:5)
      """;

  private static final String WINSTON =
      "boom\nError: boom\n"
          + "    at handler (file:///app/src/app.mjs:10:11)\n"
          + "    at Layer.handle [as handle_request] "
          + "(/app/node_modules/express/lib/router/layer.js:95:5)";

  private static final String CAUSED_BY =
      """
      Error: outer
          at a (/app/src/a.js:1:1)
      caused by: Error: inner
          at b (/app/src/b.js:2:2)
      """;

  private static String fingerprint(final String message) {
    return ErrorGrouper.group(message).fingerprint();
  }

  @Test
  void 제목은_예외_줄이고_위치는_가장_안쪽_앱_코드다() {
    final ErrorGroup group = ErrorGrouper.group(PINO);
    assertEquals("TypeError: Cannot read properties of undefined (reading 'id')", group.title());
    assertEquals("orders/service.js:OrderService.create", group.location());
  }

  @Test
  void 줄_번호와_값과_라이브러리_프레임이_달라도_같은_에러다() {
    final String other =
        PINO.replace("order 12", "order 99")
            .replace("'id'", "'name'")
            .replace("service.js:42:17", "service.js:57:3")
            .replace("server.js:18:5", "server.js:20:1")
            .replace("Router.handle", "Route.dispatch")
            .replace("task_queues:105:5", "task_queues:95:5");
    assertEquals(fingerprint(PINO), fingerprint(other));
  }

  @Test
  void 예외_종류나_앱_함수가_다르면_다른_에러다() {
    assertNotEquals(fingerprint(PINO), fingerprint(PINO.replace("TypeError", "RangeError")));
    assertNotEquals(
        fingerprint(PINO), fingerprint(PINO.replace("OrderService.create", "OrderService.update")));
  }

  @Test
  void winston_스택과_파일_주소() {
    final ErrorGroup group = ErrorGrouper.group(WINSTON);
    assertEquals("Error: boom", group.title());
    assertEquals("src/app.mjs:handler", group.location());
  }

  @Test
  void 오류_코드가_있는_예외_종류() {
    final String message =
        "Error [ERR_HTTP_HEADERS_SENT]: Cannot set headers after they are sent to the client\n"
            + "    at ServerResponse.setHeader (node:_http_outgoing:659:11)\n"
            + "    at send (/app/src/routes.js:30:9)";
    final ErrorGroup group = ErrorGrouper.group(message);
    assertEquals(
        "Error [ERR_HTTP_HEADERS_SENT]: Cannot set headers after they are sent to the client",
        group.title());
    assertEquals("src/routes.js:send", group.location());
    assertNotEquals(
        fingerprint(message), fingerprint(message.replace("HEADERS_SENT", "INVALID_ARG")));
  }

  @Test
  void 원인_예외_프레임도_포함한다() {
    assertEquals("src/a.js:a", ErrorGrouper.group(CAUSED_BY).location());
    assertNotEquals(fingerprint(CAUSED_BY), fingerprint(CAUSED_BY.replace("at b", "at c")));
  }

  @Test
  void 이름_없는_함수와_Windows_경로() {
    final String anonymous =
        "Error: x\n    at /app/src/x.js:5:3\n    at Object.<anonymous> (/a.js:1:1)";
    assertEquals("src/x.js", ErrorGrouper.group(anonymous).location());
    final String windows = "Error: x\n    at run (C:\\app\\src\\job.js:3:7)";
    assertEquals("src/job.js:run", ErrorGrouper.group(windows).location());
  }

  @Test
  void 시각이나_주소로_시작하는_at_줄은_노드_프레임이_아니다() {
    final String time =
        "Failed\njava.lang.IllegalStateException: boom\n"
            + "\tat com.example.A.b(A.java:1)\n  at 2026-12-09 10:20:30";
    assertEquals("java.lang.IllegalStateException: boom", ErrorGrouper.group(time).title());
    assertEquals("com.example.A.b", ErrorGrouper.group(time).location());
    final String address =
        "Connection failed\njava.net.ConnectException: refused\n  at fe80::1:5432";
    assertEquals("java.net.ConnectException: refused", ErrorGrouper.group(address).title());
    assertEquals("fe80::1:5432", ErrorGrouper.group(address).location());
  }

  @Test
  void php_아닌_파일의_Uncaught는_노드로_묶는다() {
    final String message =
        "Error: Uncaught Error: connect failed in pool localhost:5432\n"
            + "    at connect (/app/src/db.js:3:9)";
    final ErrorGroup group = ErrorGrouper.group(message);
    assertEquals("Error: Uncaught Error: connect failed in pool localhost:5432", group.title());
    assertEquals("src/db.js:connect", group.location());
  }

  @Test
  void 앱_프레임이_없으면_가장_안쪽_프레임이다() {
    final String message =
        "SyntaxError: Unexpected token\n"
            + "    at JSON.parse (<anonymous>)\n"
            + "    at parse (/app/node_modules/body-parser/lib/types/json.js:92:19)";
    assertEquals("<anonymous>:JSON.parse", ErrorGrouper.group(message).location());
  }
}
