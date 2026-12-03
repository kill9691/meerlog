package io.monitor.core.grouping;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Java 스택트레이스 텍스트 → 정규화된 "class#method" 목록.
 *
 * <p>배포마다 바뀌는 값은 제거한다: 라인 번호, 모듈 prefix(java.base/), 프록시·CGLIB·람다의 생성 번호.
 * "Caused by:" 이하 프레임도 순서대로 포함한다.
 */
final class StackFrames {

    private static final Pattern CGLIB = Pattern.compile("\\$\\$(SpringCGLIB|EnhancerBySpringCGLIB|FastClassBySpringCGLIB)\\$\\$[0-9a-f]+");
    // Svc$$Lambda/0x000001f2 (JDK 21+), Svc$$Lambda$123/0x0000abcd (구버전). '/'가 들어 있어 모듈 prefix보다 먼저 처리
    private static final Pattern LAMBDA_CLASS = Pattern.compile("\\$\\$Lambda(\\$\\d+)?(/0x[0-9a-fA-F]+)?");
    private static final Pattern PROXY = Pattern.compile("\\$Proxy\\d+");
    private static final Pattern LAMBDA_METHOD = Pattern.compile("^lambda\\$(.+)\\$\\d+$");
    private static final Pattern GENERATED_ACCESSOR = Pattern.compile("(GeneratedMethodAccessor|GeneratedConstructorAccessor)\\d+");

    private StackFrames() {
    }

    static List<String> parse(String stacktrace) {
        if (stacktrace == null || stacktrace.isBlank()) {
            return List.of();
        }
        List<String> frames = new ArrayList<>();
        // lines()는 \n, \r\n 모두 처리 (Windows에서 돈 앱은 \r\n)
        stacktrace.lines().map(String::trim).filter(l -> l.startsWith("at ")).forEach(line -> {
            String frame = normalize(line.substring(3));
            if (frame != null) {
                frames.add(frame);
            }
        });
        return frames;
    }

    /** "app//com.x.Foo$$SpringCGLIB$$0.bar(Foo.java:12)" → "com.x.Foo#bar" */
    static String normalize(String raw) {
        String s = raw;
        int paren = s.indexOf('(');
        if (paren >= 0) {
            s = s.substring(0, paren);
        }
        s = LAMBDA_CLASS.matcher(s).replaceAll("\\$\\$Lambda");
        int slash = s.lastIndexOf('/');   // 모듈/클래스로더 prefix
        if (slash >= 0) {
            s = s.substring(slash + 1);
        }
        int dot = s.lastIndexOf('.');
        if (dot <= 0 || dot == s.length() - 1) {
            return null;
        }
        String cls = s.substring(0, dot);
        String method = s.substring(dot + 1);

        cls = CGLIB.matcher(cls).replaceAll("");
        cls = PROXY.matcher(cls).replaceAll("\\$Proxy");
        cls = GENERATED_ACCESSOR.matcher(cls).replaceAll("$1");
        method = LAMBDA_METHOD.matcher(method).replaceAll("lambda\\$$1");
        return cls + "#" + method;
    }
}
