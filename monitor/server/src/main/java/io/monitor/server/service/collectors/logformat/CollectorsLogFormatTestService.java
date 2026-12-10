package io.monitor.server.service.collectors.logformat;

import io.monitor.server.dto.collectors.logformat.CollectorsLogFormatTestDto;
import io.monitor.server.logformat.CompiledLogFormat;
import io.monitor.server.logformat.InvalidLogFormatException;
import io.monitor.server.logformat.LogFormatSyntax;
import io.monitor.server.logformat.LogFormatTimeoutException;
import io.monitor.server.vo.collectors.logformat.CollectorsLogFormatTestVo;
import java.time.Clock;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class CollectorsLogFormatTestService {

  private final Clock clock;

  public CollectorsLogFormatTestService(final Clock clock) {
    this.clock = clock;
  }

  public CollectorsLogFormatTestDto.Post.Res test(final CollectorsLogFormatTestDto.Post.Req req) {
    final CompiledLogFormat format;
    try {
      format = LogFormatSyntax.compile(req.logFormat().strip());
    } catch (final InvalidLogFormatException e) {
      return CollectorsLogFormatTestDto.Post.Res.invalid(e.problem(), e.detail().orElse(null));
    }
    final Clock zoned = clock.withZone(zoneOf(req.timeZone()));
    final List<CollectorsLogFormatTestVo.Post.Line> results = new ArrayList<>();
    boolean timedOut = false;
    for (final String line : req.lines()) {
      try {
        results.add(
            format
                .parse(line, zoned, CompiledLogFormat.LINE_TIME_LIMIT)
                .map(CollectorsLogFormatTestVo.Post.Line::from)
                .orElseGet(CollectorsLogFormatTestVo.Post.Line::continuation));
      } catch (final LogFormatTimeoutException e) {
        timedOut = true;
        results.add(CollectorsLogFormatTestVo.Post.Line.continuation());
      }
    }
    return CollectorsLogFormatTestDto.Post.Res.valid(timedOut, results);
  }

  private static ZoneId zoneOf(final String timeZone) {
    if (timeZone == null) {
      return ZoneId.systemDefault();
    }
    return ZoneId.of(timeZone);
  }
}
