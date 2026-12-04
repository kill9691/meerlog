package io.monitor.server.vo;

import io.monitor.server.entity.CollectorAppEntity;
import io.monitor.server.entity.CollectorEntity;
import java.util.List;

public interface CollectorsVo {

  interface Get {

    record Collector(
        long id,
        String name,
        String serverUrl,
        String logCharset,
        String timeZone,
        List<App> apps) {

      public static Collector from(final CollectorEntity entity) {
        return new Collector(
            entity.getId(),
            entity.getName(),
            entity.getServerUrl(),
            entity.getLogCharset(),
            entity.getTimeZone(),
            entity.getApps().stream().map(App::from).toList());
      }
    }

    record App(String name, String logDir) {

      private static App from(final CollectorAppEntity entity) {
        return new App(entity.getName(), entity.getLogDir());
      }
    }
  }
}
