package io.monitor.server.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;

public interface AccountDto {

  int MAX_USERNAME_LENGTH = 50;
  int MIN_PASSWORD_BYTES = 8;
  int MAX_PASSWORD_BYTES = 72;
  String NO_CONTROL_CHARS = "\\P{C}*";

  private static boolean isValidPassword(final String password) {
    if (password == null) {
      return false;
    }
    final int bytes = password.getBytes(StandardCharsets.UTF_8).length;
    return bytes >= MIN_PASSWORD_BYTES && bytes <= MAX_PASSWORD_BYTES;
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
