package io.monitor.collector;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CollectorPropertiesTest {

  @Test
  void 헬스_체크_주소를_첫_등호_기준으로_나눈다() {
    final Map<String, String> urls =
        properties(
                " order = http://localhost:8080/actuator/health ,"
                    + "pay=http://localhost:8081/health?a=b,,잘못된항목,=http://x,빈주소=")
            .healthUrlsByApp();

    assertEquals(
        Map.of(
            "order", "http://localhost:8080/actuator/health",
            "pay", "http://localhost:8081/health?a=b"),
        urls);
    assertEquals(List.of("order", "pay"), List.copyOf(urls.keySet()));
  }

  @Test
  void 헬스_체크_주소가_없으면_비어_있다() {
    assertEquals(Map.of(), properties("").healthUrlsByApp());
    assertEquals(Map.of(), properties(null).healthUrlsByApp());
  }

  private static CollectorProperties properties(final String healthUrls) {
    return new CollectorProperties(
        "http://server", "", "host", "logs", StandardCharsets.UTF_8, healthUrls, "");
  }
}
