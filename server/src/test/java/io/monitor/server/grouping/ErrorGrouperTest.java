package io.monitor.server.grouping;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

class ErrorGrouperTest {

  private static final String NPE =
      """
      주문 1 처리 실패

      java.lang.NullPointerException: order 1 is null
      \tat java.base/java.util.Objects.requireNonNull(Objects.java:220) ~[na:na]
      \tat com.example.OrderService$$SpringCGLIB$$0.lambda$pay$3(OrderService.java:28) ~[!/:na]
      \tat org.springframework.web.Foo.invoke(Foo.java:252) ~[spring-web.jar!/:7.0]
      \tat com.example.OrderController.pay(OrderController.java:10) ~[!/:na]
      """;

  private static String fingerprint(final String message) {
    return ErrorGrouper.group(message).fingerprint();
  }

  @Test
  void 제목은_예외이고_위치는_프레임워크가_아닌_첫_코드다() {
    final ErrorGroup group = ErrorGrouper.group(NPE);
    assertEquals("java.lang.NullPointerException: order 1 is null", group.title());
    assertEquals("com.example.OrderService.pay", group.location());
  }

  @Test
  void 줄_번호와_메시지와_프레임워크_호출이_달라도_같은_에러다() {
    final String other =
        NPE.replace("주문 1", "주문 2")
            .replace("order 1", "order 2")
            .replace("OrderService.java:28", "OrderService.java:31")
            .replace("CGLIB$$0.lambda$pay$3", "CGLIB$$1.lambda$pay$7")
            .replace("web.Foo.invoke", "web.Bar.call");
    assertEquals(fingerprint(NPE), fingerprint(other));
  }

  @Test
  void 예외_종류나_코드_위치가_다르면_다른_에러다() {
    assertNotEquals(fingerprint(NPE), fingerprint(NPE.replace("NullPointer", "IllegalState")));
    assertNotEquals(
        fingerprint(NPE),
        fingerprint(NPE.replace("OrderController.pay", "OrderController.cancel")));
  }

  @Test
  void 예외가_없으면_숫자와_ID를_뺀_메시지로_묶는다() {
    final String first = "주문 12 실패: 7f3a9c2e-1b4d-4c6e-9a10-0123456789ab";
    final String second = "주문 345 실패: 00000000-1b4d-4c6e-9a10-0123456789ff";
    assertEquals(fingerprint(first), fingerprint(second));
    assertNotEquals(fingerprint(first), fingerprint(first.replace("주문", "결제")));
    assertEquals(first, ErrorGrouper.group(first).title());
  }

  @Test
  void 장식_줄과_빈_메시지도_제목이_있다() {
    assertEquals(
        "APPLICATION FAILED TO START",
        ErrorGrouper.group("\n\n*****\nAPPLICATION FAILED TO START\n*****").title());
    assertEquals("(내용 없음)", ErrorGrouper.group("").title());
  }
}
