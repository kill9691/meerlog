package io.monitor.core.grouping;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FingerprinterTest {

    final Fingerprinter fp = new Fingerprinter(new GroupingProperties(List.of("com.example"), 5));

    // ClickHouse에 실제로 적재된 demo-app 스택트레이스 형태 (Windows → \r\n)
    static final String NPE_TRACE = """
            java.lang.NullPointerException: Cannot invoke "String.length()" because "s" is null\r
            \tat com.example.demo.DemoController.npe(DemoController.java:28)\r
            \tat java.base/jdk.internal.reflect.DirectMethodHandleAccessor.invoke(DirectMethodHandleAccessor.java:104)\r
            \tat org.springframework.web.method.support.InvocableHandlerMethod.doInvoke(InvocableHandlerMethod.java:252)\r
            \tat org.apache.tomcat.util.threads.TaskThread$WrappingRunnable.run(TaskThread.java:63)\r
            \tat java.base/java.lang.Thread.run(Thread.java:1474)\r
            """;

    @Test
    void 라인번호가_달라도_같은_fingerprint() {
        String movedLines = NPE_TRACE.replace("DemoController.java:28", "DemoController.java:31")
                .replace("Thread.java:1474", "Thread.java:1583");

        Grouping a = fp.group("java.lang.NullPointerException", "msg a", NPE_TRACE, "NPE 발생");
        Grouping b = fp.group("java.lang.NullPointerException", "msg b", movedLines, "NPE 발생");

        assertThat(a.fingerprint()).isEqualTo(b.fingerprint()).hasSize(64);
    }

    @Test
    void 예외_메시지가_달라도_같은_fingerprint() {
        Grouping a = fp.group("java.lang.IllegalArgumentException", "id=1 not found", NPE_TRACE, null);
        Grouping b = fp.group("java.lang.IllegalArgumentException", "id=2 not found", NPE_TRACE, null);

        assertThat(a.fingerprint()).isEqualTo(b.fingerprint());
    }

    @Test
    void 예외_타입이_다르면_다른_fingerprint() {
        Grouping npe = fp.group("java.lang.NullPointerException", null, NPE_TRACE, null);
        Grouping ise = fp.group("java.lang.IllegalStateException", null, NPE_TRACE, null);

        assertThat(npe.fingerprint()).isNotEqualTo(ise.fingerprint());
    }

    @Test
    void 자사_프레임이_다르면_다른_fingerprint() {
        String other = NPE_TRACE.replace("DemoController.npe", "DemoController.other");

        assertThat(fp.group("java.lang.NullPointerException", null, NPE_TRACE, null).fingerprint())
                .isNotEqualTo(fp.group("java.lang.NullPointerException", null, other, null).fingerprint());
    }

    @Test
    void 프레임워크_프레임만_바뀌면_같은_fingerprint() {
        // Spring/Tomcat 버전업으로 내부 호출 경로가 바뀌어도 자사 프레임 기준이라 동일
        String upgraded = NPE_TRACE.replace("InvocableHandlerMethod.doInvoke", "InvocableHandlerMethod.invokeForRequest");

        assertThat(fp.group("java.lang.NullPointerException", null, NPE_TRACE, null).fingerprint())
                .isEqualTo(fp.group("java.lang.NullPointerException", null, upgraded, null).fingerprint());
    }

    @Test
    void 제목과_원인위치() {
        Grouping g = fp.group("java.lang.NullPointerException", "Cannot invoke \"String.length()\"\nsecond line", NPE_TRACE, null);

        assertThat(g.title()).isEqualTo("java.lang.NullPointerException: Cannot invoke \"String.length()\"");
        assertThat(g.culprit()).isEqualTo("com.example.demo.DemoController#npe");
    }

    @Test
    void 자사_프레임이_없으면_전체_프레임으로() {
        Fingerprinter noPkg = new Fingerprinter(new GroupingProperties(List.of(), 5));
        Grouping g = noPkg.group("java.lang.NullPointerException", null, NPE_TRACE, null);

        assertThat(g.culprit()).isEqualTo("com.example.demo.DemoController#npe");
        assertThat(g.fingerprint()).isNotEqualTo(fp.group("java.lang.NullPointerException", null, NPE_TRACE, null).fingerprint());
    }

    @Test
    void 예외_없는_에러로그는_숫자_ID를_지운_메시지로_그룹핑() {
        Grouping a = fp.group(null, null, null, "주문 12345 처리 실패: user=7f3a9c2e1b4d");
        Grouping b = fp.group(null, null, null, "주문 999 처리 실패: user=0011aabbccdd");
        Grouping c = fp.group(null, null, null, "결제 999 처리 실패: user=0011aabbccdd");

        assertThat(a.fingerprint()).isEqualTo(b.fingerprint());
        assertThat(a.fingerprint()).isNotEqualTo(c.fingerprint());
        assertThat(a.title()).isEqualTo("주문 12345 처리 실패: user=7f3a9c2e1b4d");
        assertThat(a.culprit()).isNull();
    }

    @Test
    void 제목은_장식줄을_건너뛴_첫_줄() {
        Grouping g = fp.group(null, null, null, "\n\n***************************\nAPPLICATION FAILED TO START\n***\n");

        assertThat(g.title()).isEqualTo("APPLICATION FAILED TO START");
    }

    @Test
    void 프록시_람다_생성번호_정규화() {
        assertThat(StackFrames.normalize("com.example.Svc$$SpringCGLIB$$0.run(<generated>)"))
                .isEqualTo("com.example.Svc#run");
        assertThat(StackFrames.normalize("com.example.Svc.lambda$handle$3(Svc.java:10)"))
                .isEqualTo("com.example.Svc#lambda$handle");
        assertThat(StackFrames.normalize("com.example.Svc$$Lambda/0x000001f2.accept(Unknown Source)"))
                .isEqualTo("com.example.Svc$$Lambda#accept");
        assertThat(StackFrames.normalize("jdk.proxy2/jdk.proxy2.$Proxy123.find(Unknown Source)"))
                .isEqualTo("jdk.proxy2.$Proxy#find");
    }
}
