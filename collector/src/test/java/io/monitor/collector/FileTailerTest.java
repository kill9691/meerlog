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

  private static List<String> texts(final FileTailer tailer) throws IOException {
    return tailer.readLines().stream().map(FileTailer.Line::text).toList();
  }

  private FileTailer resume(final ReadPosition saved) throws IOException {
    return FileTailer.resume(file, StandardCharsets.UTF_8, ReadPosition.parse(saved.toText()));
  }

  private static ReadPosition positionOf(final FileTailer tailer) {
    return tailer.positionAt(tailer.nextLineStart());
  }

  private static List<String> readAll(final FileTailer tailer) throws IOException {
    final List<String> all = new ArrayList<>();
    for (int i = 0; i < 5; i++) {
      all.addAll(texts(tailer));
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
    assertEquals(List.of("b"), texts(tailer));
    assertEquals(0, tailer.closedFiles());
    Files.move(file, dir.resolve("app.log.1"));
    append("c\n");
    assertEquals(List.of(), texts(tailer));
    assertEquals(1, tailer.closedFiles());
    assertEquals(List.of("c"), texts(tailer));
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

  @Test
  void 저장한_위치부터_이어서_읽고_쓰는_중이던_줄은_통째로_읽는다() throws IOException {
    append("예전\n");
    final FileTailer tailer = tailer();
    append("읽음\r\n쓰는 중");
    assertEquals(List.of("읽음"), readAll(tailer));

    final ReadPosition saved = positionOf(tailer);
    append("인 줄\n꺼진 동안\n");

    final FileTailer resumed = resume(saved);
    assertEquals(List.of("쓰는 중인 줄", "꺼진 동안"), readAll(resumed));
    append("이후\n");
    assertEquals(List.of("이후"), readAll(resumed));
  }

  @Test
  void 큰_파일도_이어서_읽고_그_뒤_교체도_알아챈다() throws IOException {
    append("예전 로그\n".repeat(50_000));
    final ReadPosition saved = positionOf(tailer());
    append("꺼진 동안\n");
    final FileTailer resumed = resume(saved);
    assertEquals(List.of("꺼진 동안"), readAll(resumed));
    Files.move(file, dir.resolve("app.log.1"));
    append("새 파일\n");
    assertEquals(List.of("새 파일"), readAll(resumed));
  }

  @Test
  void 꺼진_동안_파일이_교체되면_새_파일을_처음부터_읽는다() throws IOException {
    append("옛 파일\n");
    final ReadPosition saved = positionOf(tailer());
    Files.move(file, dir.resolve("app.log.1"));
    append("새 파일이 옛 파일보다 크다\n");
    assertEquals(List.of("새 파일이 옛 파일보다 크다"), readAll(resume(saved)));

    Files.writeString(file, "x\n");
    assertEquals(List.of("x"), readAll(resume(saved)));
  }

  @Test
  void 줄의_시작_위치를_알려준다() throws IOException {
    final FileTailer tailer = tailer();
    append("ab\r\n가\nc");
    assertEquals(
        List.of(new FileTailer.Line("ab", 0), new FileTailer.Line("가", 4)), tailer.readLines());
    assertEquals(8, tailer.nextLineStart());
  }
}
