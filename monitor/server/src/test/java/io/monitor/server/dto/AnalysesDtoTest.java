package io.monitor.server.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AnalysesDtoTest {

  private static final Validator VALIDATOR =
      Validation.buildDefaultValidatorFactory().getValidator();

  @ParameterizedTest
  @CsvSource({
    "24,ko,Asia/Seoul,true",
    "168,en,UTC,true",
    "0,ko,UTC,false",
    "169,ko,UTC,false",
    ",ko,UTC,false",
    "24,fr,UTC,false",
    "24,ko,Mars/Base,false",
    "24,ko,,false"
  })
  void 기간과_언어와_시간대를_확인한다(
      final Integer hours, final String language, final String timeZone, final boolean valid) {
    final AnalysesDto.Post.Req req =
        new AnalysesDto.Post.Req(null, " ", hours, language, timeZone);
    assertEquals(valid, VALIDATOR.validate(req).isEmpty());
    assertEquals(null, req.question());
  }
}
