package io.monitor.server.dto;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AccountDtoTest {

  private static final Validator VALIDATOR =
      Validation.buildDefaultValidatorFactory().getValidator();

  private static boolean isValidPassword(final String password) {
    return VALIDATOR.validate(new AccountDto.Post.Req("admin", password)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"Abcdefghi1!", "비밀번호테스트열자a1!", "aaaaaaaaa1@", "P@ssword123"})
  void 영문_숫자_특수문자_10자_이상이면_통과한다(final String password) {
    assertTrue(isValidPassword(password));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "Abcdefg1!", // 9자
        "Abcdefghij1", // 특수문자 없음
        "Abcdefghij!", // 숫자 없음
        "1234567890!", // 영문 없음
        "aaaaaaaaaaaa" // 숫자·특수문자 없음
      })
  void 복잡도나_길이가_모자라면_막는다(final String password) {
    assertFalse(isValidPassword(password));
  }

  @Test
  void 짧은_것도_빈것도_막는다() {
    assertFalse(isValidPassword(""));
    assertFalse(isValidPassword("A1!"));
  }

  @Test
  void bcrypt_한계인_72바이트를_넘으면_막는다() {
    assertFalse(isValidPassword("A1!" + "a".repeat(70)));
    assertTrue(isValidPassword("A1!" + "a".repeat(69))); // 정확히 72바이트
  }

  @Test
  void 비밀번호_변경도_같은_규칙을_쓴다() {
    assertTrue(
        VALIDATOR.validate(new AccountDto.Put.Password.Req("old", "Abcdefghi1!")).isEmpty());
    assertFalse(VALIDATOR.validate(new AccountDto.Put.Password.Req("old", "weak")).isEmpty());
  }
}
