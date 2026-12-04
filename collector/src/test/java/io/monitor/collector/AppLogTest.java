package io.monitor.collector;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AppLogTest {

  @TempDir Path logDir;

  @Test
  void 폴더_이름을_앱_이름으로_쓰고_교체된_옛_로그는_뺀다() throws IOException {
    final Path order = create("order/order2.log");
    final Path shop = create("shop/app.log");
    create("shop/app.log.2026-12-03.0.gz");
    create("shop/app.2026-12-03.log");
    create("shop/app-20261203.0.log");
    create("shop/app.1.log");
    create("outside.log");

    assertEquals(
        List.of(new AppLog("order", order), new AppLog("shop", shop)), AppLog.findAll(logDir));
  }

  private Path create(final String name) throws IOException {
    final Path file = logDir.resolve(name);
    Files.createDirectories(file.getParent());
    return Files.createFile(file);
  }
}
