package io.monitor.collector;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReadPositionsTest {

  private static final ReadPosition POSITION = new ReadPosition(42, Sha256.hex(new byte[0]));
  private static final AppLog ORDER = new AppLog("order", Path.of("/logs/order/app.log"));
  private static final AppLog PAY = new AppLog("pay", Path.of("/logs/pay/app.log"));

  @TempDir Path dir;

  @Test
  void 앱마다_따로_저장하고_다시_읽는다() {
    positions(dir.resolve("state")).save(ORDER, POSITION);

    assertEquals(Optional.of(POSITION), positions(dir.resolve("state")).load(ORDER));
    assertEquals(Optional.empty(), positions(dir.resolve("state")).load(PAY));
  }

  @Test
  void 깨진_파일은_저장하지_않은_것으로_본다() throws IOException {
    positions(dir).save(ORDER, POSITION);
    try (Stream<Path> files = Files.list(dir)) {
      Files.writeString(files.findFirst().orElseThrow(), "");
    }

    assertEquals(Optional.empty(), positions(dir).load(ORDER));
  }

  @Test
  void 폴더가_없거나_쓸_수_없어도_멈추지_않는다() throws IOException {
    final ReadPositions off =
        new ReadPositions(
            new CollectorProperties("", "", "", "", StandardCharsets.UTF_8, "", ""));
    final Path notFolder = Files.writeString(dir.resolve("file"), "x");

    assertDoesNotThrow(() -> off.save(ORDER, POSITION));
    assertEquals(Optional.empty(), off.load(ORDER));
    assertDoesNotThrow(() -> positions(notFolder).save(ORDER, POSITION));
  }

  private static ReadPositions positions(final Path stateDir) {
    return new ReadPositions(
        new CollectorProperties(
            "", "", "", "", StandardCharsets.UTF_8, "", stateDir.toString()));
  }
}
