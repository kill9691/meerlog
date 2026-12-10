package io.monitor.server.vo;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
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

    record CollectorWithToken(@JsonUnwrapped Collector collector, String token, String image) {

      public static CollectorWithToken from(final CollectorEntity entity, final String image) {
        return new CollectorWithToken(Collector.from(entity), entity.getToken(), image);
      }

      @Override
      public String toString() {
        return "CollectorsVo.Get.CollectorWithToken";
      }
    }

    record App(String name, String logDir, String healthUrl, String logFormat) {

      private static App from(final CollectorAppEntity entity) {
        return new App(
            entity.getName(), entity.getLogDir(), entity.getHealthUrl(), entity.getLogFormat());
      }
    }
  }
}
