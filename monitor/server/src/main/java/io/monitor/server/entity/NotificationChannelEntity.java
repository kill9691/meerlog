package io.monitor.server.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "notification_channel")
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class NotificationChannelEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Enumerated(EnumType.STRING)
  private Type type;

  private String name;
  private String url;
  private String botToken;
  private String chatId;
  private String language;
  private boolean enabled;
  private boolean newIssue;
  private boolean reopenedIssue;
  private boolean collector;
  private boolean app;

  public boolean hasSecret() {
    if (type == Type.TELEGRAM) {
      return botToken != null;
    }
    return url != null;
  }

  public boolean canUpdate(final NotificationChannelEntity changed) {
    return changed.hasSecret() || changed.type == type;
  }

  public void update(final NotificationChannelEntity changed) {
    if (changed.hasSecret()) {
      url = changed.url;
      botToken = changed.botToken;
    }
    type = changed.type;
    name = changed.name;
    chatId = changed.chatId;
    language = changed.language;
    enabled = changed.enabled;
    newIssue = changed.newIssue;
    reopenedIssue = changed.reopenedIssue;
    collector = changed.collector;
    app = changed.app;
  }

  public enum Type {
    SLACK,
    DISCORD,
    GOOGLE_CHAT,
    TELEGRAM
  }
}
