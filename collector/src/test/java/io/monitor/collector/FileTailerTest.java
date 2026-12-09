package io.monitor.collector;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.CleanupMode;
import org.junit.jupiter.api.io.TempDir;

class FileTailerTest {

  @TempDir(cleanup = CleanupMode.NEVER)
  Path dir;

  Path file;

  @BeforeEach
  void setUp() {
    file = dir.resolve("app.log");
  }

  private void append(final String text) throws IOException {
    Files.writeString(file, text, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
  }

  private FileTailer tailer() throws IOException {
    return FileTailer.fromEnd(file, StandardCharsets.UTF_8);
  }

  private static List<String> readAll(final FileTailer tailer) throws IOException {
    final List<String> all = new ArrayList<>();
    for (int i = 0; i < 5; i++) {
      all.addAll(tailer.readLines());
    }
    return all;
  }

  @Test
  void 시작_이후에_추가된_완성된_줄만_읽는다() throws IOException {
    append("예전 로그\n");
    final FileTailer tailer = tailer();
    append("새 로그\r\n쓰는 중");
    assertEquals(List.of("새 로그"), readAll(tailer));
    append("인 줄\n");
    assertEquals(List.of("쓰는 중인 줄"), readAll(tailer));
  }

  @Test
  void 파일이_나중에_생기면_처음부터_읽는다() throws IOException {
    final FileTailer tailer = tailer();
    assertEquals(List.of(), readAll(tailer));
    append("첫 줄\n");
    assertEquals(List.of("첫 줄"), readAll(tailer));
  }

  @Test
  void 로그_파일이_교체되면_옛_파일의_나머지와_새_파일을_모두_읽는다() throws IOException {
    append("a\n");
    final FileTailer tailer = tailer();
    append("b\n");
    Files.move(file, dir.resolve("app.log.1"));
    append("새 파일이 옛 파일보다 커도 알아챈다\n");
    assertEquals(List.of("b", "새 파일이 옛 파일보다 커도 알아챈다"), readAll(tailer));
  }

  @Test
  void 교체된_파일을_닫으면_닫은_파일_수가_늘어난다() throws IOException {
    append("a\n");
    final FileTailer tailer = tailer();
    append("b\n");
    assertEquals(List.of("b"), tailer.readLines());
    assertEquals(0, tailer.closedFiles());
    Files.move(file, dir.resolve("app.log.1"));
    append("c\n");
    assertEquals(List.of(), tailer.readLines());
    assertEquals(1, tailer.closedFiles());
    assertEquals(List.of("c"), tailer.readLines());
  }

  @Test
  void 파일을_비우고_다시_쓰면_처음부터_읽는다() throws IOException {
    append("오래된 긴 내용\n");
    final FileTailer tailer = tailer();
    Files.writeString(file, "x\n");
    assertEquals(List.of("x"), readAll(tailer));
  }

  @Test
  void 큰_파일도_시작_이후에_추가된_줄만_한_번씩_읽는다() throws IOException {
    append(("예전 로그" + System.lineSeparator()).repeat(50_000));
    final FileTailer tailer = tailer();
    append("새 로그 1" + System.lineSeparator());
    assertEquals(List.of("새 로그 1"), readAll(tailer));
    append("새 로그 2" + System.lineSeparator());
    assertEquals(List.of("새 로그 2"), readAll(tailer));
  }

  @Test
  void 빈_파일이_교체돼도_새_파일을_읽는다() throws IOException {
    append("");
    final FileTailer tailer = tailer();
    assertEquals(List.of(), readAll(tailer));
    Files.move(file, dir.resolve("app.log.1"));
    append("새 파일" + System.lineSeparator());
    assertEquals(List.of("새 파일"), readAll(tailer));
  }
}
