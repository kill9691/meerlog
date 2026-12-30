package io.monitor.server.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;

public interface AccountDto {

  int MAX_USERNAME_LENGTH = 50;
  int MIN_PASSWORD_LENGTH = 10;
  int MAX_PASSWORD_BYTES = 72;
  String NO_CONTROL_CHARS = "\\P{C}*";

  java.util.regex.Pattern HAS_LETTER = java.util.regex.Pattern.compile("\\p{L}");
  java.util.regex.Pattern HAS_DIGIT = java.util.regex.Pattern.compile("\\p{Nd}");
  java.util.regex.Pattern HAS_SPECIAL = java.util.regex.Pattern.compile("[^\\p{L}\\p{Nd}]");

  // 영문·숫자·특수문자를 모두 포함한 10자 이상(최대 72바이트, bcrypt 한계)
  private static boolean isValidPassword(final String password) {
    if (password == null) {
      return false;
    }
    if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
      return false;
    }
    if (password.codePointCount(0, password.length()) < MIN_PASSWORD_LENGTH) {
      return false;
    }
    return HAS_LETTER.matcher(password).find()
        && HAS_DIGIT.matcher(password).find()
        && HAS_SPECIAL.matcher(password).find();
  }

  interface Post {

    record Req(
        @NotBlank @Size(max = MAX_USERNAME_LENGTH) @Pattern(regexp = NO_CONTROL_CHARS)
            String username,
        String password) {

      @AssertTrue
      public boolean isPasswordValid() {
        return isValidPassword(password);
      }

      @Override
      public String toString() {
        return "AccountDto.Post.Req";
      }
    }
  }

  interface Put {

    interface Password {

      record Req(@NotNull String currentPassword, String newPassword) {

        @AssertTrue
        public boolean isNewPasswordValid() {
          return isValidPassword(newPassword);
        }

        @Override
        public String toString() {
          return "AccountDto.Put.Password.Req";
        }
      }
    }
  }
}
