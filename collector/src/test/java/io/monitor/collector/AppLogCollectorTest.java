package io.monitor.collector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.monitor.collector.Heartbeat.LogFormatStatus;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.client.RestClient;

class AppLogCollectorTest {

  private static final String APP = "order";
  private static final Duration WAIT = Duration.ofSeconds(15);
  private static final Duration POLL = Duration.ofMillis(100);
  private static final String JVM_LINE =
      "2026-12-09T10:00:00.000+09:00  INFO 1 --- [main] a.B : ";

  @TempDir Path dir;

  private final List<LogEvent> sent = new CopyOnWriteArrayList<>();
  private final ExecutorService executor = Executors.newSingleThreadExecutor();
  private final AppLogFormats logFormats = new AppLogFormats(ParsedLogs.NOW);
  private final AppStatusTracker tracker = new AppStatusTracker(logFormats);
  private ReadPositions positions;
  private Path file;
  private AppLog appLog;

  @BeforeEach
  void setUp() throws IOException {
    file = dir.resolve(APP).resolve("app.log");
    Files.createDirectories(file.getParent());
    append(JVM_LINE + "before start\n");
    appLog = new AppLog(APP, file);
    positions =
        new ReadPositions(
            new CollectorProperties(
                "", "", "host", ".", StandardCharsets.UTF_8, "", dir.resolve("state").toString()));
  }

  @AfterEach
  void tearDown() {
    executor.shutdownNow();
  }

  @Test
  void 첫_신호_응답_전에는_읽지_않고_그동안_쓰인_줄은_응답_뒤에_읽는다() throws Exception {
    start();
    append(JVM_LINE + "during wait\n");
    Thread.sleep(Duration.ofMillis(2500));
    assertEquals(List.of(), sent);

    logFormats.responded();

    awaitMessages(List.of("during wait"));
  }

  @Test
  void 형식이_바뀌면_열린_로그를_마무리하고_새_형식으로_읽는다() throws Exception {
    logFormats.apply(Map.of(APP, "{level} | {message}"));
    logFormats.responded();
    start();

    append("ERROR | first\n  continued\nnot a start line\n");
    awaitMessages(List.of("first\n  continued\nnot a start line"));
    assertEquals(LogFormatStatus.APPLIED, statusReport().logFormatStatus());

    append("WARN | still open\n");
    awaitPolls(3);
    logFormats.apply(Map.of(APP, "{level} # {message}"));
    append("WARN # second\n");
    awaitMessages(
        List.of("first\n  continued\nnot a start line", "still open", "second"));
    assertEquals("WARN", sent.getLast().level());
    assertEquals(List.of(CustomLogFormat.NAME), statusReport().formats());

    logFormats.apply(Map.of());
    append(JVM_LINE + "auto again\n");
    awaitMessages(
        List.of("first\n  continued\nnot a start line", "still open", "second", "auto again"));
    assertEquals(List.of("JVM"), statusReport().formats());
    assertEquals(LogFormatStatus.AUTO, statusReport().logFormatStatus());
  }

  @Test
  void 형식에_맞는_줄_없이_버린_줄만_있으면_NO_MATCH() throws Exception {
    logFormats.apply(Map.of(APP, "[{level}] {message}"));
    logFormats.responded();
    start();
    statusReport();

    append("no match 1\nno match 2\n");
    awaitPolls(3);

    assertEquals(LogFormatStatus.NO_MATCH, statusReport().logFormatStatus());
    assertEquals(LogFormatStatus.APPLIED, statusReport().logFormatStatus());
  }

  @Test
  void 보내지_않은_열린_로그의_시작_위치를_저장한다() throws Exception {
    logFormats.responded();
    start();
    append(JVM_LINE + "sent\n");
    awaitMessages(List.of("sent"));
    awaitPolls(1);
    executor.shutdownNow();
    append(JVM_LINE + "while down\n\tat a.B.c(B.java:1)\n");

    final FileTailer resumed =
        FileTailer.resume(file, StandardCharsets.UTF_8, positions.load(appLog).orElseThrow());
    final List<String> lines = resumed.readLines().stream().map(FileTailer.Line::text).toList();

    assertEquals(List.of(JVM_LINE + "while down", "\tat a.B.c(B.java:1)"), lines);
  }

  private void start() throws IOException {
    final FileTailer tailer = FileTailer.fromEnd(file, StandardCharsets.UTF_8);
    executor.submit(
        new AppLogCollector(
            appLog, tailer, new RecordingSender(), tracker, logFormats, positions));
  }

  private Heartbeat.App statusReport() {
    return tracker.report(dir, Map.of()).getFirst();
  }

  private void append(final String text) throws IOException {
    Files.writeString(file, text, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
  }

  private void awaitMessages(final List<String> expected) throws InterruptedException {
    final long deadline = System.nanoTime() + WAIT.toNanos();
    while (messages().size() < expected.size() && System.nanoTime() < deadline) {
      Thread.sleep(POLL);
    }
    assertEquals(expected, messages());
  }

  private static void awaitPolls(final int seconds) throws InterruptedException {
    Thread.sleep(Duration.ofSeconds(seconds));
  }

  private List<String> messages() {
    return sent.stream().map(LogEvent::message).toList();
  }

  private final class RecordingSender extends LogSender {

    private RecordingSender() {
      super(
          new CollectorProperties(
              "http://localhost:1", "token", "host", ".", StandardCharsets.UTF_8, "", ""),
          RestClient.builder());
    }

    @Override
    void sendUntilDelivered(final String app, final List<LogEvent> events) {
      assertTrue(app.equals(APP), app);
      sent.addAll(events);
    }
  }
}
