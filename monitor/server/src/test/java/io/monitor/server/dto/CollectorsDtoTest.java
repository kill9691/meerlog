package io.monitor.server.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Arrays;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class CollectorsDtoTest {

  private static final Validator VALIDATOR =
      Validation.buildDefaultValidatorFactory().getValidator();
  private static final String URL = "http://10.0.0.5:8081";

  private static boolean isValid(
      final String name,
      final String serverUrl,
      final String logCharset,
      final String timeZone,
      final CollectorsDto.Post.App... apps) {
    return VALIDATOR
        .validate(
            new CollectorsDto.Post.Req(
                name, serverUrl, logCharset, timeZone, Arrays.asList(apps)))
        .isEmpty();
  }

  private static CollectorsDto.Post.App app(final String name, final String logDir) {
    return new CollectorsDto.Post.App(name, logDir, null, null);
  }

  private static boolean isValidHealthUrl(final String healthUrl) {
    return isValid(
        "PC1",
        URL,
        "UTF-8",
        "Asia/Seoul",
        new CollectorsDto.Post.App("order", "/logs", healthUrl, null));
  }

  private static boolean isValidLogFormat(final String logFormat) {
    return isValid(
        "PC1",
        URL,
        "UTF-8",
        "Asia/Seoul",
        new CollectorsDto.Post.App("order", "/logs", null, logFormat));
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(
      strings = {
        "{time} [{level}] {logger} - {message}",
        "regex:^(?<time>\\S+ \\S+) (?<message>.*)",
        "   "
      })
  void 올바른_로그_형식(final String logFormat) {
    assertTrue(isValidLogFormat(logFormat));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "{time} {level}",
        "{message} {message}",
        "{foo} {message}",
        "regex:(",
        "regex:(?<msg>.*)"
      })
  void 잘못된_로그_형식(final String logFormat) {
    assertFalse(isValidLogFormat(logFormat));
  }

  @Test
  void 빈_로그_형식은_null이다() {
    assertNull(new CollectorsDto.Post.App("order", "/logs", null, "").logFormat());
    assertNull(new CollectorsDto.Post.App("order", "/logs", null, "  ").logFormat());
    assertEquals(
        "{level} {message}",
        new CollectorsDto.Post.App("order", "/logs", null, " {level} {message}\t").logFormat());
    assertTrue(isValidLogFormat("{message}\t"));
  }

  private static boolean isValidName(final String name) {
    return isValid(name, URL, "UTF-8", "Asia/Seoul", app("order", "/logs"));
  }

  private static boolean isValidAppName(final String name) {
    return isValid("PC1", URL, "UTF-8", "Asia/Seoul", app(name, "/logs"));
  }

  private static boolean isValidUrl(final String serverUrl) {
    return isValid("PC1", serverUrl, "UTF-8", "Asia/Seoul", app("order", "/logs"));
  }

  private static boolean isValidLogDir(final String logDir) {
    return isValid("PC1", URL, "UTF-8", "Asia/Seoul", app("order", logDir));
  }

  @ParameterizedTest
  @ValueSource(strings = {"PC1", "주문.서버_1-a", "1"})
  void 올바른_이름(final String name) {
    assertTrue(isValidName(name));
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"-a", ".a", "a b", "a/b", "a\n", "a$b", "a:b", "a.", "a.."})
  void 잘못된_이름(final String name) {
    assertFalse(isValidName(name));
    assertFalse(isValidAppName(name));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"con", "PRN", "aux", "nul", "nul.txt", "Com1", "com9.a.b", "lpt1", "LPT9"})
  void 앱_이름은_Windows_예약_이름이면_안_된다(final String name) {
    assertFalse(isValidAppName(name));
    assertTrue(isValidName(name));
  }

  @ParameterizedTest
  @ValueSource(strings = {"console", "com", "com0", "com10", "nul-1", "a.nul", "order.api", "a"})
  void 예약_이름과_비슷한_앱_이름은_쓸_수_있다(final String name) {
    assertTrue(isValidAppName(name));
  }

  @Test
  void 이름은_100자까지다() {
    assertTrue(isValidName("a".repeat(100)));
    assertFalse(isValidName("a".repeat(101)));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {URL, "HTTPS://monitor.example.com/a-b/~c_d/", "http://[::1]:8081", "http://pc2"})
  void 올바른_서버_주소(final String serverUrl) {
    assertTrue(isValidUrl(serverUrl));
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(
      strings = {
        "http://", "ftp://a", "http://a b", "http://a'", "http://a\"", "http://a`", "http://$a",
        "http://a\\", "http://a;b", "http://a&b", "http://a|b", "http://a<b", "http://a>b",
        "http://a(b", "http://a)b", "http://a\n", "http://a\u2019b", "http://a/%20", "http://a/#b",
        "http://a/!b", "http://a:port", "http://user@a", "https://monitor.example.com/path?a=1"
      })
  void 잘못된_서버_주소(final String serverUrl) {
    assertFalse(isValidUrl(serverUrl));
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(
      strings = {
        "http://localhost:8080", "https://order.example.com/actuator/health", "http://[::1]:8081/"
      })
  void 올바른_헬스_체크_주소(final String healthUrl) {
    assertTrue(isValidHealthUrl(healthUrl));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        " ", "localhost:8080", "ftp://a", "http://a b", "http://a'", "http://a\"", "http://$a",
        "http://a;b", "http://a&b", "http://a|b", "http://a,b", "http://a=b", "http://a/#b",
        "http://a\n", "http://a/health?full=1"
      })
  void 잘못된_헬스_체크_주소(final String healthUrl) {
    assertFalse(isValidHealthUrl(healthUrl));
  }

  @Test
  void 헬스_체크_주소는_500자까지고_빈_문자열은_null이다() {
    final String prefix = "http://a/";
    assertTrue(isValidHealthUrl(prefix + "a".repeat(500 - prefix.length())));
    assertFalse(isValidHealthUrl(prefix + "a".repeat(501 - prefix.length())));
    assertNull(new CollectorsDto.Post.App("order", "/logs", "", null).healthUrl());
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"/", "/var/log/order", "C:\\", "C:\\주문 앱\\logs", "d:/order (1)/logs"})
  void 올바른_로그_폴더(final String logDir) {
    assertTrue(isValidLogDir(logDir));
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(
      strings = {
        "logs", "C:logs", "\\\\server\\logs", "/a'", "/a\"", "/a`", "/$a", "/%a%", "/a,b", "/a;b",
        "/a&b", "/a|b", "/a<b", "/a>b", "/a\n", "/a\tb", "/a\0", "/a\u2028b", "/a\u201Db",
        "/a!b"
      })
  void 잘못된_로그_폴더(final String logDir) {
    assertFalse(isValidLogDir(logDir));
  }

  @Test
  void 인코딩과_시간대는_자바가_아는_이름이어야_한다() {
    assertTrue(isValid("PC1", URL, "MS949", "UTC", app("order", "/logs")));
    assertFalse(isValid("PC1", URL, "UTF-99", "UTC", app("order", "/logs")));
    assertFalse(isValid("PC1", URL, "UTF 8", "UTC", app("order", "/logs")));
    assertFalse(isValid("PC1", URL, null, "UTC", app("order", "/logs")));
    assertFalse(isValid("PC1", URL, "UTF-8", "Asia/Nowhere", app("order", "/logs")));
    assertFalse(isValid("PC1", URL, "UTF-8", null, app("order", "/logs")));
  }

  @Test
  void 앱은_1개에서_50개까지고_이름이_겹치면_안_된다() {
    assertFalse(isValid("PC1", URL, "UTF-8", "UTC"));
    assertFalse(isValid("PC1", URL, "UTF-8", "UTC", (CollectorsDto.Post.App) null));
    assertFalse(isValid("PC1", URL, "UTF-8", "UTC", app("order", "/a"), app("ORDER", "/b")));
    assertTrue(isValid("PC1", URL, "UTF-8", "UTC", apps(50)));
    assertFalse(isValid("PC1", URL, "UTF-8", "UTC", apps(51)));
  }

  private static CollectorsDto.Post.App[] apps(final int count) {
    return IntStream.range(0, count)
        .mapToObj(i -> app("app" + i, "/logs"))
        .toArray(CollectorsDto.Post.App[]::new);
  }
}
