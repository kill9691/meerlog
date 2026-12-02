package com.example.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 수집 파이프라인 검증용 엔드포인트.
 * /npe  : 예외를 잡아서 log.error(msg, e) — exception.* 속성이 붙는 경로
 * /boom : 처리되지 않은 예외 — Spring/Tomcat 에러 로그로 수집되는 경로
 */
@RestController
public class DemoController {

    private static final Logger log = LoggerFactory.getLogger(DemoController.class);

    @GetMapping("/ok")
    public String ok() {
        log.info("ok called");
        return "ok";
    }

    @GetMapping("/npe")
    public String npe() {
        try {
            String s = null;
            s.length();
        } catch (Exception e) {
            log.error("NPE 발생", e); // 예외 객체를 넘겨야 exception.stacktrace 속성이 붙음
        }
        return "npe";
    }

    @GetMapping("/boom")
    public String boom() {
        throw new IllegalStateException("unhandled boom");
    }
}
