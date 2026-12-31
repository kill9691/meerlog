package io.monitor.server.analysis;

// 메시지는 화면에 보여줄 짧은 코드다. AI 서버의 응답 내용은 담지 않는다
public class AiException extends RuntimeException {

  static final String TIMEOUT = "timeout";
  static final String CONNECTION_FAILED = "connection failed";
  static final String HTTP_PREFIX = "HTTP ";
  static final String INVALID_RESPONSE = "invalid response";
  static final String NO_ANSWER = "no answer";
  static final String NOT_CONFIGURED = "not configured";
  static final String INTERRUPTED = "interrupted";
  static final String INTERNAL = "internal";

  AiException(final String code) {
    super(code);
  }
}
