package com.example.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
@RestController
public class DemoApplication {

  private static final Logger log = LoggerFactory.getLogger(DemoApplication.class);

  public static void main(final String[] args) {
    SpringApplication.run(DemoApplication.class, args);
  }

  @GetMapping("/ok")
  public String ok() {
    log.info("정상 호출");
    return "ok";
  }

  @GetMapping("/npe")
  public String npe() {
    try {
      final String missing = null;
      missing.length();
    } catch (final Exception e) {
      log.error("NPE 발생", e);
    }
    return "npe";
  }

  @GetMapping("/boom")
  public String boom() {
    throw new IllegalStateException("unhandled boom");
  }
}
