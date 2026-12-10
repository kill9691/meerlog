package io.monitor.server.logformat;

import java.util.Optional;

public class InvalidLogFormatException extends Exception {

  private final LogFormatProblem problem;
  private final String detail;

  InvalidLogFormatException(final LogFormatProblem problem) {
    this(problem, null);
  }

  InvalidLogFormatException(final LogFormatProblem problem, final String detail) {
    super(problem.name());
    this.problem = problem;
    this.detail = detail;
  }

  public LogFormatProblem problem() {
    return problem;
  }

  public Optional<String> detail() {
    return Optional.ofNullable(detail);
  }
}
