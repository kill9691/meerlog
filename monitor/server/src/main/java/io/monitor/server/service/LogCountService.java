package io.monitor.server.service;

import io.monitor.server.dto.LogsDto;
import io.monitor.server.repository.LogCountRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class LogCountService {

  public static final Duration MINUTE = Duration.ofMinutes(1);
  public static final Duration HOUR = Duration.ofHours(1);
  private static final Comparator<Key> LOCK_ORDER =
      Comparator.comparing(Key::bucketAt).thenComparing(Key::level);

  private final LogCountRepository logCountRepository;

  public LogCountService(final LogCountRepository logCountRepository) {
    this.logCountRepository = logCountRepository;
  }

  public void add(final LogsDto.Post.Req req) {
    countByBucket(req.logs(), MINUTE)
        .forEach(
            (key, count) ->
                logCountRepository.addMinute(key.bucketAt(), req.app(), key.level(), count));
    countByBucket(req.logs(), HOUR)
        .forEach(
            (key, count) ->
                logCountRepository.addHour(key.bucketAt(), req.app(), key.level(), count));
  }

  static Map<Key, Long> countByBucket(final List<LogsDto.Post.Log> logs, final Duration size) {
    return logs.stream()
        .collect(
            Collectors.groupingBy(
                log -> new Key(TimeBuckets.floor(log.time(), size), log.level()),
                () -> new TreeMap<>(LOCK_ORDER),
                Collectors.counting()));
  }

  record Key(Instant bucketAt, String level) {}
}
