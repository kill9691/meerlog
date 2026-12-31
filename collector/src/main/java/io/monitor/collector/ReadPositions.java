package io.monitor.collector;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** 로그 파일마다 어디까지 보냈는지 저장한다. 수집기가 다시 켜지면 그 위치부터 읽는다. */
@Component
class ReadPositions {

  private static final Logger log = LoggerFactory.getLogger(ReadPositions.class);
  private static final String SUFFIX = ".position";
  private static final String TEMP_SUFFIX = ".tmp";

  private final Optional<Path> stateDir;
  private final AtomicBoolean saveFailed = new AtomicBoolean();

  ReadPositions(final CollectorProperties properties) {
    this.stateDir = properties.stateDirPath();
  }

  Optional<ReadPosition> load(final AppLog appLog) {
    if (stateDir.isEmpty()) {
      return Optional.empty();
    }
    final Path saved = fileOf(stateDir.get(), appLog);
    try {
      return Optional.of(ReadPosition.parse(Files.readString(saved, StandardCharsets.UTF_8)));
    } catch (final NoSuchFileException notSavedYet) {
      return Optional.empty();
    } catch (final IOException | IllegalArgumentException e) {
      log.warn("저장한 읽기 위치를 쓸 수 없습니다: {} ({})", appLog.file(), e.toString());
      return Optional.empty();
    }
  }

  void save(final AppLog appLog, final ReadPosition position) {
    if (stateDir.isEmpty()) {
      return;
    }
    final Path target = fileOf(stateDir.get(), appLog);
    final Path temp = target.resolveSibling(target.getFileName() + TEMP_SUFFIX);
    try {
      Files.createDirectories(stateDir.get());
      Files.writeString(temp, position.toText(), StandardCharsets.UTF_8);
      Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
      saveFailed.set(false);
    } catch (final IOException e) {
      if (saveFailed.compareAndSet(false, true)) {
        log.warn("읽은 위치를 저장하지 못했습니다. 다시 켜면 그동안의 로그가 빠질 수 있습니다: {}", e.toString());
      }
    }
  }

  private static Path fileOf(final Path stateDir, final AppLog appLog) {
    final String key = appLog.app() + "/" + appLog.file().getFileName();
    return stateDir.resolve(Sha256.hex(key.getBytes(StandardCharsets.UTF_8)) + SUFFIX);
  }
}
