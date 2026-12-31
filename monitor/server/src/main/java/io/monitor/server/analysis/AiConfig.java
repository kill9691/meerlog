package io.monitor.server.analysis;

public record AiConfig(String baseUrl, String model, String apiKey) {

  @Override
  public String toString() {
    return "AiConfig[baseUrl=" + baseUrl + ", model=" + model + "]";
  }
}
