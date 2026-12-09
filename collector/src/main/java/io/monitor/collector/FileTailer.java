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

  List<String> readLines() throws IOException {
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

  private void skipExistingContent() throws IOException {
    boolean hasMore = readChunk();
    if (head.size() == HEAD_BYTES) {
      channel.position(Math.max(channel.position(), channel.size()));
    }
    while (hasMore) {
      hasMore = readChunk();
    }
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
  }

  private List<String> splitLines() {
    final List<String> lines = new ArrayList<>();
    while (buffer.hasRemaining()) {
      final byte next = buffer.get();
      if (next != '\n') {
        partialLine.write(next);
      }
      if (next == '\n' || partialLine.size() >= MAX_LINE_BYTES) {
        lines.add(withoutCarriageReturn(partialLine.toString(charset)));
        partialLine.reset();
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
