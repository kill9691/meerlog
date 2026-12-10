package io.monitor.collector;

final class InvalidLogFormatException extends Exception {

  private final LogFormatProblem problem;
  private final String detail;

  InvalidLogFormatException(final LogFormatProblem problem, final String detail) {
    super(problem.name() + detailSuffix(detail));
    this.problem = problem;
    this.detail = detail;
  }

  InvalidLogFormatException(final LogFormatProblem problem) {
    this(problem, null);
  }

  LogFormatProblem problem() {
    return problem;
  }

  String detail() {
    return detail;
  }

  private static String detailSuffix(final String detail) {
    if (detail == null) {
      return "";
    }
    return ": " + detail;
  }
}
