package io.monitor.server.service.issues;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.monitor.server.entity.IssueEntity;
import io.monitor.server.vo.issues.IssuesTrendingVo;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class IssuesTrendingServiceTest {

  private static final Instant SINCE = Instant.parse("2026-12-09T06:00:00Z");
  private static final Instant BEFORE = Instant.parse("2026-12-09T05:59:59Z");

  private static IssueEntity issue(final Instant createdAt, final Instant reopenedAt) {
    try {
      final Constructor<IssueEntity> constructor = IssueEntity.class.getDeclaredConstructor();
      constructor.setAccessible(true);
      final IssueEntity issue = constructor.newInstance();
      set(issue, "createdAt", createdAt);
      set(issue, "reopenedAt", reopenedAt);
      return issue;
    } catch (final ReflectiveOperationException e) {
      throw new IllegalStateException(e);
    }
  }

  private static void set(final IssueEntity issue, final String name, final Object value)
      throws ReflectiveOperationException {
    final Field field = IssueEntity.class.getDeclaredField(name);
    field.setAccessible(true);
    field.set(issue, value);
  }

  @ParameterizedTest
  @CsvSource({
    "10,0,true",
    "9,0,false",
    "30,10,true",
    "29,10,false",
    "100,40,false",
    "120,40,true"
  })
  void 최근_1시간_10건_이상이고_평소의_3배_이상이면_급증이다(
      final long recentCount, final double hourlyAverage, final boolean surging) {
    assertEquals(surging, IssuesTrendingService.isSurging(recentCount, hourlyAverage));
  }

  @Test
  void 평소_횟수는_앞_24시간의_시간당_평균이다() {
    assertEquals(4.5, IssuesTrendingService.hourlyAverage(108));
  }

  @ParameterizedTest
  @CsvSource({
    "2026-12-10T06:20:11Z,2026-12-10T05:30:00Z",
    "2026-12-10T06:20:00Z,2026-12-10T05:30:00Z",
    "2026-12-10T06:29:59Z,2026-12-10T05:30:00Z"
  })
  void 최근_1시간은_진행_중_칸을_포함한_10분_칸_6개다(final String now, final String recentFrom) {
    assertEquals(
        Instant.parse(recentFrom), IssuesTrendingService.recentFrom(Instant.parse(now)));
  }

  @Test
  void 종류는_급증_재발_새_순서다() {
    assertEquals(
        List.of(
            IssuesTrendingVo.Get.Kind.SURGING,
            IssuesTrendingVo.Get.Kind.REOPENED,
            IssuesTrendingVo.Get.Kind.NEW),
        IssuesTrendingService.kindsOf(issue(SINCE, SINCE), 10, 0, SINCE));
  }

  @Test
  void 기준_시각_전에_만들어지거나_재발한_이슈는_새_재발이_아니다() {
    assertEquals(List.of(), IssuesTrendingService.kindsOf(issue(BEFORE, BEFORE), 9, 0, SINCE));
    assertEquals(List.of(), IssuesTrendingService.kindsOf(issue(BEFORE, null), 0, 0, SINCE));
  }
}
