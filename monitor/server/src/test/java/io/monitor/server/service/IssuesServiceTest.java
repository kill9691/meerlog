package io.monitor.server.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.monitor.server.dto.LogsDto;
import io.monitor.server.entity.IssueEntity;
import io.monitor.server.notification.NotificationEvent;
import io.monitor.server.repository.IssueCountRepository;
import io.monitor.server.repository.IssueQueryRepository;
import io.monitor.server.repository.IssueRepository;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class IssuesServiceTest {

  private static final Instant T1 = Instant.parse("2026-12-09T00:00:00Z");
  private static final Instant T2 = Instant.parse("2026-12-09T00:00:01Z");
  private static final Instant T3 = Instant.parse("2026-12-09T00:09:59Z");
  private static final Instant T4 = Instant.parse("2026-12-09T00:10:00Z");
  private static final Instant NOW = Instant.parse("2026-12-10T00:00:00Z");
  private static final String NPE =
      """
      Request failed
      java.lang.NullPointerException: coupon
      \tat com.example.order.OrderService.applyCoupon(OrderService.java:10)""";
  private static final String IAE =
      """
      Bad input
      java.lang.IllegalArgumentException: price
      \tat com.example.order.OrderService.price(OrderService.java:20)""";

  private final Map<String, IssueEntity> issues = new HashMap<>();
  private final List<Object> events = new ArrayList<>();
  private final List<String> countAdds = new ArrayList<>();
  private final IssuesService service =
      new IssuesService(
          issueRepository(),
          issueQueryRepository(),
          issueCountRepository(),
          events::add,
          Clock.fixed(NOW, ZoneOffset.UTC));

  private IssueCountRepository issueCountRepository() {
    return (IssueCountRepository)
        Proxy.newProxyInstance(
            IssueCountRepository.class.getClassLoader(),
            new Class<?>[] {IssueCountRepository.class},
            (proxy, method, args) -> {
              countAdds.add(args[0] + "/" + args[1] + "/" + args[2]);
              return 1;
            });
  }

  private IssueRepository issueRepository() {
    return (IssueRepository)
        Proxy.newProxyInstance(
            IssueRepository.class.getClassLoader(),
            new Class<?>[] {IssueRepository.class},
            (proxy, method, args) -> {
              if (!"insertIfMissing".equals(method.getName())) {
                throw new UnsupportedOperationException(method.getName());
              }
              final String key = args[0] + "/" + args[1];
              if (issues.containsKey(key)) {
                return 0;
              }
              issues.put(
                  key,
                  issue(issues.size() + 1L, (String) args[0], (String) args[2], (String) args[3]));
              return 1;
            });
  }

  private IssueQueryRepository issueQueryRepository() {
    return new IssueQueryRepository(null) {
      @Override
      public Optional<IssueEntity> findForUpdate(final String app, final String fingerprint) {
        return Optional.ofNullable(issues.get(app + "/" + fingerprint));
      }
    };
  }

  private static IssueEntity issue(
      final long id, final String app, final String title, final String location) {
    try {
      final Constructor<IssueEntity> constructor = IssueEntity.class.getDeclaredConstructor();
      constructor.setAccessible(true);
      final IssueEntity issue = constructor.newInstance();
      set(issue, "id", id);
      set(issue, "app", app);
      set(issue, "title", title);
      set(issue, "location", location);
      set(issue, "firstSeen", T1);
      set(issue, "lastSeen", T1);
      set(issue, "hosts", new String[0]);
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

  private static LogsDto.Post.Log error(final String message) {
    return error(message, T2);
  }

  private static LogsDto.Post.Log error(final String message, final Instant time) {
    return new LogsDto.Post.Log(time, "ERROR", "order", message);
  }

  private void save(final LogsDto.Post.Log... logs) {
    service.groupErrors(new LogsDto.Post.Req("web-01", "order-service", List.of(logs)));
  }

  private List<NotificationEvent.Issue> issueEvents() {
    return events.stream()
        .filter(NotificationEvent.Issue.class::isInstance)
        .map(NotificationEvent.Issue.class::cast)
        .toList();
  }

  @Test
  void 같은_요청의_같은_이슈는_한_번만_알린다() {
    save(error(NPE), error(NPE), error(NPE), error(IAE));
    final List<NotificationEvent.Issue> sent = issueEvents();
    assertEquals(2, sent.size());
    sent.forEach(
        event -> {
          assertFalse(event.reopened());
          assertEquals("order-service", event.app());
          assertEquals("web-01", event.host());
        });
  }

  @Test
  void 이미_있는_이슈는_알리지_않는다() {
    save(error(NPE));
    events.clear();
    save(error(NPE));
    assertEquals(List.of(), issueEvents());
  }

  @Test
  void 숨긴_이슈가_다시_생기면_재발로_한_번_알린다() {
    save(error(NPE));
    issues.values().forEach(IssueEntity::hide);
    events.clear();
    save(error(NPE), error(NPE));
    final List<NotificationEvent.Issue> sent = issueEvents();
    assertEquals(1, sent.size());
    assertTrue(sent.getFirst().reopened());
    save(error(NPE));
    assertEquals(1, issueEvents().size());
  }

  @Test
  void 숨긴_이슈가_다시_생기면_재발_시각을_현재_시각으로_남긴다() {
    save(error(NPE));
    issues.values().forEach(IssueEntity::hide);
    save(error(NPE));
    assertEquals(NOW, issues.values().iterator().next().getReopenedAt());
  }

  @Test
  void 이슈_횟수를_10분_칸별로_시각_순서대로_더한다() {
    save(error(NPE, T4), error(NPE, T1), error(NPE, T3), error(NPE, T2));
    assertEquals(
        List.of("1/2026-12-09T00:00:00Z/3", "1/2026-12-09T00:10:00Z/1"), countAdds);
  }
}
