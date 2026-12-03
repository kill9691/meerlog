package io.monitor.core.grouping;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 에러 → fingerprint.
 *
 * <ul>
 *   <li>예외가 있으면: exception.type + 프레임 상위 N개(class#method, 라인 번호 제외).
 *       자사 패키지 프레임이 있으면 그것만, 없으면 전체 프레임 사용</li>
 *   <li>예외가 없으면(log.error("...")만 호출): 숫자·UUID·hex를 지운 메시지 템플릿</li>
 *   <li>예외 메시지는 fingerprint에 넣지 않는다 (요청마다 값이 달라 같은 버그가 쪼개짐)</li>
 * </ul>
 */
@Component
public class Fingerprinter {

    static final int TITLE_MAX = 1000;

    private static final Pattern UUID = Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
    private static final Pattern HEX = Pattern.compile("\\b(0x)?[0-9a-fA-F]{8,}\\b");
    private static final Pattern NUMBER = Pattern.compile("\\d+");
    private static final Pattern SPACES = Pattern.compile("\\s+");

    private final List<String> appPackages;
    private final int maxFrames;

    public Fingerprinter(GroupingProperties props) {
        this.appPackages = props.appPackages().stream()
                .map(String::trim)
                .filter(p -> !p.isEmpty())
                .map(p -> p.endsWith(".") ? p : p + ".")
                .toList();
        this.maxFrames = props.maxFrames();
    }

    public Grouping group(@Nullable String exceptionType, @Nullable String exceptionMessage,
                          @Nullable String stacktrace, @Nullable String body) {
        if (exceptionType != null && !exceptionType.isBlank()) {
            List<String> frames = StackFrames.parse(stacktrace);
            List<String> appFrames = frames.stream().filter(this::isAppFrame).toList();
            List<String> chosen = (appFrames.isEmpty() ? frames : appFrames).stream().limit(maxFrames).toList();

            String key = "exc|" + exceptionType + "|" + String.join("|", chosen);
            String title = firstLine(exceptionMessage) == null
                    ? exceptionType
                    : exceptionType + ": " + firstLine(exceptionMessage);
            String culprit = appFrames.isEmpty() ? (frames.isEmpty() ? null : frames.getFirst()) : appFrames.getFirst();
            return new Grouping(sha256(key), truncate(title), culprit);
        }

        String message = body == null ? "" : body;
        String key = "msg|" + normalizeMessage(message);
        String title = firstLine(message) == null ? "(빈 메시지)" : firstLine(message);
        return new Grouping(sha256(key), truncate(title), null);
    }

    private boolean isAppFrame(String frame) {
        for (String p : appPackages) {
            if (frame.startsWith(p)) {
                return true;
            }
        }
        return false;
    }

    static String normalizeMessage(String message) {
        String s = UUID.matcher(message).replaceAll("?");
        s = HEX.matcher(s).replaceAll("?");
        s = NUMBER.matcher(s).replaceAll("?");
        return SPACES.matcher(s).replaceAll(" ").trim();
    }

    private static @Nullable String firstLine(@Nullable String s) {
        if (s == null) {
            return null;
        }
        // "*****" 같은 장식 줄은 건너뛰고 글자/숫자가 있는 첫 줄 (Spring Boot 기동 실패 리포트 등)
        return s.lines().map(String::trim).filter(Fingerprinter::hasLetterOrDigit).findFirst().orElse(null);
    }

    private static boolean hasLetterOrDigit(String s) {
        return s.codePoints().anyMatch(Character::isLetterOrDigit);
    }

    private static String truncate(String s) {
        return s.length() <= TITLE_MAX ? s : s.substring(0, TITLE_MAX - 1) + "…";
    }

    private static String sha256(String s) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
