package io.monitor.collector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.monitor.collector.Heartbeat.Health;
import io.monitor.collector.Heartbeat.LogFormatStatus;
import io.monitor.collector.Heartbeat.LogStatus;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AppStatusTrackerTest {

  @TempDir Path logDir;

  private final AppStatusTracker tracker = new AppStatusTracker(new AppLogFormats());

  @Test
  void 폴더와_파일과_읽기_결과로_앱_상태를_정한다() throws IOException {
    create("order/app.log");
    create("pay/app.log");
    final Path payOther = create("pay/other.log");
    create("shop/app.1.log");
    Files.createDirectories(logDir.resolve("empty"));
    tracker.linesRead("order");
    tracker.readFailed(new AppLog("pay", payOther));
    final Map<String, Health> health = new LinkedHashMap<>();
    health.put("order", Health.UP);
    health.put("billing", Health.DOWN);

    final List<Heartbeat.App> apps = tracker.report(logDir, health);

    assertEquals(
        List.of("empty", "order", "pay", "shop", "billing"),
        apps.stream().map(Heartbeat.App::name).toList());
    assertEquals(
        List.of(
            LogStatus.NO_FILE, LogStatus.OK, LogStatus.READ_ERROR, LogStatus.NO_FILE,
            LogStatus.NO_DIR),
        apps.stream().map(Heartbeat.App::logStatus).toList());
    assertEquals(
        List.of(Health.UP, Health.DOWN),
        apps.stream().map(Heartbeat.App::health).filter(h -> h != null).toList());
    assertNotNull(apps.get(1).lastLogAt());
    assertNull(apps.get(2).lastLogAt());
    assertNull(apps.get(0).health());
  }

  @Test
  void 다시_읽히면_읽기_오류가_풀린다() throws IOException {
    final Path file = create("order/app.log");
    final AppLog appLog = new AppLog("order", file);
    tracker.readFailed(appLog);
    tracker.readSucceeded(appLog);

    assertEquals(LogStatus.OK, tracker.report(logDir, Map.of()).getFirst().logStatus());
  }

  @Test
  void 로그_폴더가_없으면_헬스_체크_앱만_NO_DIR로_보낸다() {
    final List<Heartbeat.App> apps =
        tracker.report(logDir.resolve("missing"), Map.of("order", Health.UP));

    assertEquals(
        List.of(
            new Heartbeat.App(
                "order", LogStatus.NO_DIR, null, Health.UP, LogFormatStatus.AUTO, List.of())),
        apps);
  }

  private Path create(final String name) throws IOException {
    final Path file = logDir.resolve(name);
    Files.createDirectories(file.getParent());
    return Files.createFile(file);
  }
}
