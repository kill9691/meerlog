package io.monitor.server.grouping;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PhpStackGroupingTest {

  private static final String LARAVEL =
      """
      Order 12 failed {"userId":5,"exception":"[object] \
      (App\\\\Exceptions\\\\OrderException(code: 0): \
      Order 12 failed at /var/www/html/app/Services/OrderService.php:42)
      [stacktrace]
      #0 /var/www/html/app/Http/Controllers/OrderController.php(25): \
      App\\\\Services\\\\OrderService->create(Array)
      #1 /var/www/html/vendor/laravel/framework/src/Illuminate/Routing/Controller.php(54): \
      App\\\\Http\\\\Controllers\\\\OrderController->store(Object(Illuminate\\\\Http\\\\Request))
      #2 [internal function]: Illuminate\\\\Routing\\\\Controller->callAction('store', Array)
      #3 /var/www/html/public/index.php(51): \
      Illuminate\\\\Foundation\\\\Http\\\\Kernel->handle(Object(Illuminate\\\\Http\\\\Request))
      #4 {main}
      "}\s
      """;

  private static final String ERROR_LOG =
      """
      Uncaught RuntimeException: boom 12 in /app/src/Foo.php:12
      Stack trace:
      #0 /app/public/index.php(5): App\\Foo->run()
      #1 {main}
        thrown in /app/src/Foo.php on line 12
      """;

  private static final String MONOLOG_JSON =
      """
      Payment failed
      RuntimeException: boom in /app/src/Foo.php:12
      Stack trace:
      #0 /app/src/Bar.php(30)
      #1 /app/vendor/lib/x.php(3)
      #2 internal[call]:0
      """;

  private static String fingerprint(final String message) {
    return ErrorGrouper.group(message).fingerprint();
  }

  @Test
  void 라라벨_제목은_예외이고_위치는_던진_파일과_함수다() {
    final ErrorGroup group = ErrorGrouper.group(LARAVEL);
    assertEquals("App\\Exceptions\\OrderException: Order 12 failed", group.title());
    assertEquals("Services/OrderService.php:App\\Services\\OrderService->create", group.location());
  }

  @Test
  void 라라벨_값과_줄_번호와_vendor_프레임이_달라도_같은_에러다() {
    final String other =
        LARAVEL
            .replace("Order 12", "Order 99")
            .replace("\"userId\":5", "\"userId\":8")
            .replace("OrderService.php:42", "OrderService.php:45")
            .replace("OrderController.php(25)", "OrderController.php(27)")
            .replace("Controller.php(54)", "Controller.php(60)")
            .replace("callAction('store'", "callAction('update'");
    assertEquals(fingerprint(LARAVEL), fingerprint(other));
    assertEquals(fingerprint(LARAVEL), fingerprint(LARAVEL.replace("\\\\", "\\")));
  }

  @Test
  void 라라벨_예외_종류나_앱_함수가_다르면_다른_에러다() {
    assertNotEquals(
        fingerprint(LARAVEL), fingerprint(LARAVEL.replace("OrderException", "PaymentException")));
    assertNotEquals(
        fingerprint(LARAVEL),
        fingerprint(LARAVEL.replace("OrderService->create", "OrderService->cancel")));
  }

  @Test
  void 스택_없는_라라벨_예외는_던진_파일로_묶는다() {
    final String message =
        "Order failed {\"exception\":\"[object] (RuntimeException(code: 0): boom 3 at "
            + "/var/www/app/Foo.php:12)\"} []";
    final ErrorGroup group = ErrorGrouper.group(message);
    assertEquals("RuntimeException: boom 3", group.title());
    assertEquals("app/Foo.php", group.location());
    assertEquals(
        fingerprint(message),
        fingerprint(message.replace("boom 3", "boom 4").replace(":12", ":13")));
  }

  private static String queryException(final int length) {
    final StringBuilder ids = new StringBuilder();
    while (ids.length() * 2 < length) {
      ids.append(ids.length() % 97).append(", ");
    }
    final String sql =
        "SQLSTATE[42S22]: Column not found (SQL: select * from orders where id in (" + ids + "))";
    return sql
        + " {\"exception\":\"[object] (Illuminate\\\\Database\\\\QueryException(code: 42S22): "
        + sql
        + " at /var/www/html/vendor/laravel/framework/src/Illuminate/Database/Connection.php:829)\n"
        + "[stacktrace]\n"
        + "#0 /var/www/html/app/Repositories/OrderRepository.php(31): "
        + "Illuminate\\\\Database\\\\Connection->select('select', Array)\n"
        + "#1 /var/www/html/app/Services/OrderService.php(18): "
        + "App\\\\Repositories\\\\OrderRepository->findMany(Array)\n"
        + "#2 {main}\n"
        + "\"} ";
  }

  @Test
  void 긴_SQL이_든_예외는_길이와_관계없이_같은_에러다() {
    final ErrorGroup group = ErrorGrouper.group(queryException(3_000));
    assertTrue(group.title().startsWith("Illuminate\\Database\\QueryException: SQLSTATE[42S22]"));
    assertEquals(
        "Repositories/OrderRepository.php:App\\Repositories\\OrderRepository->findMany",
        group.location());
    assertEquals(group.fingerprint(), fingerprint(queryException(10_000)));
    assertEquals(group.fingerprint(), fingerprint(queryException(100_000)));
    final String shortError = queryException(10);
    assertEquals(group.fingerprint(), fingerprint(shortError));
  }

  @Test
  void error_log_Uncaught_예외() {
    final ErrorGroup group = ErrorGrouper.group(ERROR_LOG);
    assertEquals("RuntimeException: boom 12", group.title());
    assertEquals("src/Foo.php:App\\Foo->run", group.location());
    assertEquals(
        fingerprint(ERROR_LOG),
        fingerprint(ERROR_LOG.replace("boom 12", "boom 7").replace("(5)", "(6)")));
    assertEquals(fingerprint(ERROR_LOG), fingerprint("PHP Fatal error:  " + ERROR_LOG));
  }

  @Test
  void Monolog_JSON에서_만든_스택은_경로로_묶는다() {
    final ErrorGroup group = ErrorGrouper.group(MONOLOG_JSON);
    assertEquals("RuntimeException: boom", group.title());
    assertEquals("src/Foo.php", group.location());
    assertEquals(
        fingerprint(MONOLOG_JSON),
        fingerprint(MONOLOG_JSON.replace("Bar.php(30)", "Bar.php(31)").replace("x.php", "y.php")));
    assertNotEquals(
        fingerprint(MONOLOG_JSON), fingerprint(MONOLOG_JSON.replace("Bar.php", "Baz.php")));
  }

  @Test
  void 스택_없는_Monolog_JSON_예외도_PHP로_묶는다() {
    final ErrorGroup group =
        ErrorGrouper.group("Payment failed\nLogicException: x in /app/a.php:3");
    assertEquals("LogicException: x", group.title());
    assertEquals("app/a.php", group.location());
  }

  @Test
  void 예외_아닌_Fatal은_메시지로_묶는다() {
    final String message =
        "PHP Fatal error:  Allowed memory size of 134217728 bytes exhausted "
            + "(tried to allocate 20480 bytes) in /app/a.php on line 5";
    final ErrorGroup group = ErrorGrouper.group(message);
    assertEquals(message, group.title());
    assertNull(group.location());
    assertEquals(fingerprint(message), fingerprint(message.replace("20480", "4096")));
  }
}
