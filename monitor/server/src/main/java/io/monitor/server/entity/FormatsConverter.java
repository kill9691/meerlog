package io.monitor.server.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Arrays;
import java.util.List;

@Converter
public class FormatsConverter implements AttributeConverter<List<String>, String> {

  private static final String SEPARATOR = ",";

  @Override
  public String convertToDatabaseColumn(final List<String> formats) {
    if (formats == null) {
      return "";
    }
    return String.join(SEPARATOR, formats);
  }

  @Override
  public List<String> convertToEntityAttribute(final String column) {
    if (column == null || column.isEmpty()) {
      return List.of();
    }
    return Arrays.stream(column.split(SEPARATOR)).toList();
  }
}
