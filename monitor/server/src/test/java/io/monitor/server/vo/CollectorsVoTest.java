package io.monitor.server.vo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import io.monitor.server.entity.CollectorEntity;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class CollectorsVoTest {

  private static final String IMAGE = "ghcr.io/kill9691/meerlog-collector:0.2.0";
  private static final CollectorEntity COLLECTOR =
      CollectorEntity.builder().id(1L).name("PC1").token("secret").apps(List.of()).build();

  @Test
  void 토큰은_상세_응답에만_있고_toString에는_없다() {
    final CollectorsVo.Get.CollectorWithToken detail =
        CollectorsVo.Get.CollectorWithToken.from(COLLECTOR, IMAGE);
    final JsonMapper mapper = JsonMapper.shared();
    assertEquals("secret", mapper.valueToTree(detail).get("token").asString());
    assertEquals("PC1", mapper.valueToTree(detail).get("name").asString());
    assertFalse(mapper.valueToTree(CollectorsVo.Get.Collector.from(COLLECTOR)).has("token"));
    assertFalse(detail.toString().contains("secret"));
  }

  @Test
  void 수집기_이미지는_상세_응답에만_있다() {
    final JsonMapper mapper = JsonMapper.shared();
    final JsonNode detail =
        mapper.valueToTree(CollectorsVo.Get.CollectorWithToken.from(COLLECTOR, IMAGE));
    assertEquals(IMAGE, detail.get("image").asString());
    assertEquals(1L, detail.get("id").asLong());
    assertFalse(mapper.valueToTree(CollectorsVo.Get.Collector.from(COLLECTOR)).has("image"));
  }
}
