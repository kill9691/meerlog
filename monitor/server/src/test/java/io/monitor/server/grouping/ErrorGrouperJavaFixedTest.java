package io.monitor.server.grouping;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ErrorGrouperJavaFixedTest {

  private static final String SPRING_EXCEPTION =
      """
      Servlet.service() for servlet [dispatcherServlet] in context with path [] threw exception \
      [Request processing failed: java.lang.IllegalArgumentException: invalid id abc] with root cause

      java.lang.IllegalArgumentException: invalid id abc
      \tat com.example.order.OrderService.find(OrderService.java:42) ~[classes/:na]
      \tat com.example.order.OrderController.get(OrderController.java:21) ~[classes/:na]
      \tat java.base/jdk.internal.reflect.DirectMethodHandleAccessor.invoke(\
      DirectMethodHandleAccessor.java:103) ~[na:na]
      \tat org.springframework.web.method.support.InvocableHandlerMethod.doInvoke(\
      InvocableHandlerMethod.java:255) ~[spring-web-7.0.1.jar:7.0.1]
      \tat org.apache.catalina.core.ApplicationFilterChain.doFilter(\
      ApplicationFilterChain.java:138) ~[tomcat-embed-core-11.0.14.jar:11.0.14]
      """;

  private static final String CAUSED_BY =
      """
      Unexpected error occurred in scheduled task
      org.springframework.dao.DataIntegrityViolationException: could not execute statement
      \tat org.springframework.orm.jpa.vendor.HibernateJpaDialect.convert(\
      HibernateJpaDialect.java:290)
      \tat com.example.batch.SyncJob.run(SyncJob.java:55)
      \tat java.base/java.lang.Thread.run(Thread.java:1583)
      Caused by: org.hibernate.exception.ConstraintViolationException: could not execute statement
      \tat org.hibernate.exception.internal.SQLStateConversionDelegate.convert(\
      SQLStateConversionDelegate.java:97)
      \t... 12 common frames omitted
      Caused by: org.postgresql.util.PSQLException: ERROR: duplicate key value
      \tat org.postgresql.core.v3.QueryExecutorImpl.receiveErrorResponse(\
      QueryExecutorImpl.java:2733)
      \tat com.example.batch.SyncRepository.save(SyncRepository.java:12)
      \t... 20 common frames omitted
      """;

  private static final String LAMBDA_AND_PROXY =
      """
      Async task failed
      java.lang.IllegalStateException: closed
      \tat com.example.pay.PayClient$$Lambda/0x000001f2c8a3b000.apply(Unknown Source)
      \tat com.example.pay.PayService$$EnhancerBySpringCGLIB$$5f2a9c1d.lambda$charge$4(\
      PayService.java:77)
      \tat java.base/java.util.concurrent.CompletableFuture$AsyncSupply.run(\
      CompletableFuture.java:1768)
      """;

  private static final String MESSAGE_ONLY = "Failed to send notification to channel 42 (retry 3)";

  private static final String EXCEPTION_WITHOUT_FRAMES =
      "Failed\njava.lang.IllegalStateException: boom 17";

  private static final String LOGBACK_STACK =
      "Failed\njava.lang.IllegalStateException: boom\n"
          + "\tat com.example.OrderService.create(OrderService.java:10)";

  private static final String ECS_JSON_STACK =
      "Failed\njava.lang.IllegalStateException: boom\n"
          + "\tat com.example.OrderService.create(OrderService.java:10)\n";

  private static final String NODE_STACK = "Failed\nError: boom\n    at create (/app/orders.js:10:5)";

  @Test
  void 스프링_일반_예외() {
    assertEquals(
        new ErrorGroup(
            "e06f16165447dd674175485a1f99f6729564f329586fceb6e732694a27974923",
            "java.lang.IllegalArgumentException: invalid id abc",
            "com.example.order.OrderService.find"),
        ErrorGrouper.group(SPRING_EXCEPTION));
  }

  @Test
  void 원인_예외가_이어진_로그() {
    assertEquals(
        new ErrorGroup(
            "2a8320fdbd4d66c53b1a83a5ac5ce7261503f0c034dca6cc07f21eb3720b981e",
            "org.springframework.dao.DataIntegrityViolationException: could not execute statement",
            "com.example.batch.SyncJob.run"),
        ErrorGrouper.group(CAUSED_BY));
  }

  @Test
  void 람다와_프록시_프레임() {
    assertEquals(
        new ErrorGroup(
            "424df49df11f8a95f2ebc2f7a2a5dc0919a6b0824f9dccb52921c91a65947f20",
            "java.lang.IllegalStateException: closed",
            "com.example.pay.PayClient.apply"),
        ErrorGrouper.group(LAMBDA_AND_PROXY));
  }

  @Test
  void 메시지만_있는_에러() {
    assertEquals(
        new ErrorGroup(
            "24d152ea3068691d12193c4523530c20880f3974a0edcda3057e1d622f27613c",
            "Failed to send notification to channel 42 (retry 3)",
            null),
        ErrorGrouper.group(MESSAGE_ONLY));
  }

  @Test
  void 프레임_없는_예외() {
    assertEquals(
        new ErrorGroup(
            "4cf695ce64b38414aea61bbdd45ffdcd45b9ffb0be14b93afb29b458bbda4268",
            "java.lang.IllegalStateException: boom 17",
            null),
        ErrorGrouper.group(EXCEPTION_WITHOUT_FRAMES));
  }

  @Test
  void JSON으로_온_자바_스택은_텍스트_로그와_같은_에러다() {
    final ErrorGroup expected =
        new ErrorGroup(
            "bcfc545fa1b0fba08e242b1dd6b0de5a2a1155bea472d90711e4bf443285aa71",
            "java.lang.IllegalStateException: boom",
            "com.example.OrderService.create");
    assertEquals(expected, ErrorGrouper.group(LOGBACK_STACK));
    assertEquals(expected, ErrorGrouper.group(ECS_JSON_STACK));
  }

  @Test
  void 노드_스택은_노드_방식으로_묶는다() {
    assertEquals(
        new ErrorGroup(
            "fc40e2915ed124404b5aea0c88616830f648ce46aa8e89aa783cea71fd94e5ad",
            "Error: boom",
            "app/orders.js:create"),
        ErrorGrouper.group(NODE_STACK));
  }
}
