package io.monitor.collector;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class FileTailer {

  private static final Logger log = LoggerFactory.getLogger(FileTailer.class);
  private static final int CHUNK_BYTES = 256 * 1024;
  private static final int HEAD_BYTES = 1024;
  private static final int END_OF_FILE = -1;
  private static final int MAX_LINE_BYTES = 1024 * 1024;

  private final Path path;
  private final Charset charset;
  private final ByteBuffer buffer = ByteBuffer.allocate(CHUNK_BYTES);
  private final ByteArrayOutputStream head = new ByteArrayOutputStream();
  private final ByteArrayOutputStream partialLine = new ByteArrayOutputStream();
  private FileChannel channel;
  private long closedFiles;
  private long lineStart;
  private int lineBytes;

  record Line(String text, long start) {}

  private FileTailer(final Path path, final Charset charset) {
    this.path = path;
    this.charset = charset;
  }

  static FileTailer fromStart(final Path path, final Charset charset) {
    return new FileTailer(path, charset);
  }

  static FileTailer fromEnd(final Path path, final Charset charset) throws IOException {
    final FileTailer tailer = new FileTailer(path, charset);
    if (Files.exists(path)) {
      tailer.channel = tailer.open();
      tailer.skipExistingContent();
    }
    return tailer;
  }

  /** 저장한 위치부터 읽는다. 그동안 파일이 교체됐으면 새 파일을 처음부터 읽는다. */
  static FileTailer resume(final Path path, final Charset charset, final ReadPosition saved)
      throws IOException {
    final FileTailer tailer = new FileTailer(path, charset);
    if (Files.exists(path)) {
      tailer.channel = tailer.open();
      tailer.moveTo(saved);
    }
    return tailer;
  }

  List<Line> readLines() throws IOException {
    if (channel == null) {
      if (!Files.exists(path)) {
        return List.of();
      }
      channel = open();
    }
    if (readChunk()) {
      return splitLines();
    }
    if (!isEmptySoFar() && !isReplacedByNewFile()) {
      return List.of();
    }
    final boolean oldFileHasRemainder = readChunk();
    if (oldFileHasRemainder) {
      return splitLines();
    }
    closeCurrentFile();
    return List.of();
  }

  long closedFiles() {
    return closedFiles;
  }

  long nextLineStart() {
    return lineStart;
  }

  ReadPosition positionAt(final long offset) {
    final int headLength = headLength(offset);
    return new ReadPosition(offset, Sha256.hex(Arrays.copyOf(head.toByteArray(), headLength)));
  }

  private static int headLength(final long offset) {
    return (int) Math.min(HEAD_BYTES, offset);
  }

  private void moveTo(final ReadPosition saved) throws IOException {
    if (channel.size() < saved.offset()) {
      return;
    }
    final ByteBuffer savedHead = ByteBuffer.allocate(headLength(saved.offset()));
    int read = 0;
    while (read >= 0 && savedHead.hasRemaining()) {
      read = channel.read(savedHead);
    }
    if (savedHead.hasRemaining() || !Sha256.hex(savedHead.array()).equals(saved.headHash())) {
      channel.position(0);
      return;
    }
    head.writeBytes(savedHead.array());
    channel.position(saved.offset());
    lineStart = saved.offset();
  }

  private void skipExistingContent() throws IOException {
    boolean hasMore = readChunk();
    if (head.size() == HEAD_BYTES) {
      channel.position(Math.max(channel.position(), channel.size()));
    }
    while (hasMore) {
      hasMore = readChunk();
    }
    lineStart = channel.position();
  }

  private boolean readChunk() {
    final boolean hasData = readOrEndOfFile(channel, buffer.clear()) > 0;
    buffer.flip();
    rememberHead();
    return hasData;
  }

  private static int readOrEndOfFile(final FileChannel source, final ByteBuffer target) {
    try {
      return source.read(target);
    } catch (final IOException e) {
      log.debug("읽기 오류를 파일 끝으로 처리합니다: {}", e.toString());
      return END_OF_FILE;
    }
  }

  private void rememberHead() {
    final int missing = HEAD_BYTES - head.size();
    head.write(buffer.array(), 0, Math.min(missing, buffer.limit()));
  }

  private boolean isEmptySoFar() {
    return head.size() == 0;
  }

  private boolean isReplacedByNewFile() throws IOException {
    try {
      refreshCachedAttributes();
    } catch (final NoSuchFileException newFileNotCreatedYet) {
      return false;
    }
    try (FileChannel current = open()) {
      final ByteBuffer currentHead = ByteBuffer.allocate(head.size());
      int read = readOrEndOfFile(current, currentHead);
      while (read > 0 && currentHead.hasRemaining()) {
        read = readOrEndOfFile(current, currentHead);
      }
      currentHead.flip();
      return !currentHead.equals(ByteBuffer.wrap(head.toByteArray(), 0, currentHead.limit()));
    } catch (final NoSuchFileException newFileNotCreatedYet) {
      return false;
    }
  }

  private void refreshCachedAttributes() throws IOException {
    Files.readAttributes(path, BasicFileAttributes.class);
  }

  private void closeCurrentFile() throws IOException {
    channel.close();
    channel = null;
    closedFiles++;
    head.reset();
    partialLine.reset();
    lineStart = 0;
    lineBytes = 0;
  }

  private List<Line> splitLines() {
    final List<Line> lines = new ArrayList<>();
    while (buffer.hasRemaining()) {
      final byte next = buffer.get();
      lineBytes++;
      if (next != '\n') {
        partialLine.write(next);
      }
      if (next == '\n' || partialLine.size() >= MAX_LINE_BYTES) {
        lines.add(new Line(withoutCarriageReturn(partialLine.toString(charset)), lineStart));
        partialLine.reset();
        lineStart += lineBytes;
        lineBytes = 0;
      }
    }
    return lines;
  }

  private static String withoutCarriageReturn(final String line) {
    if (line.endsWith("\r")) {
      return line.substring(0, line.length() - 1);
    }
    return line;
  }

  private FileChannel open() throws IOException {
    return FileChannel.open(path, StandardOpenOption.READ);
  }
}
