package io.monitor.server.dto;

import jakarta.validation.constraints.NotNull;

public interface SessionDto {

  interface Get {

    record Res(boolean accountExists, boolean loggedIn, boolean passwordExpired) {}
  }

  interface Post {

    record Req(@NotNull String username, @NotNull String password) {

      @Override
      public String toString() {
        return "SessionDto.Post.Req";
      }
    }
  }
}
