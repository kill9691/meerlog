package io.monitor.core.log;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ErrorLogController.class)
class ErrorLogControllerTest {

    static final Instant NOW = Instant.parse("2026-12-02T09:00:00Z");

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

    @Autowired
    MockMvc mvc;

    @MockitoBean
    ErrorLogRepository repository;

    @Test
    void 기본값은_최근60분_50건() throws Exception {
        when(repository.findErrors(any(), any(), any(), anyInt())).thenReturn(List.of(
                new ErrorLog(NOW.minusSeconds(5), "demo-app", "ERROR", 17, "NPE 발생",
                        "java.lang.NullPointerException", "boom", "abc", "def")));

        mvc.perform(get("/api/logs/errors"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].serviceName").value("demo-app"))
                .andExpect(jsonPath("$[0].exceptionType").value("java.lang.NullPointerException"))
                .andExpect(jsonPath("$[0].timestamp").value("2026-12-02T08:59:55Z"));

        verify(repository).findErrors(NOW.minus(Duration.ofMinutes(60)), NOW, null, 50);
    }

    @Test
    void 서비스_필터와_기간_전달() throws Exception {
        mvc.perform(get("/api/logs/errors").param("service", "order-api").param("minutes", "5").param("limit", "10"))
                .andExpect(status().isOk());

        verify(repository).findErrors(NOW.minus(Duration.ofMinutes(5)), NOW, "order-api", 10);
    }

    @Test
    void 범위를_벗어난_limit은_400() throws Exception {
        mvc.perform(get("/api/logs/errors").param("limit", "501"))
                .andExpect(status().isBadRequest());

        verify(repository, never()).findErrors(any(), any(), any(), anyInt());
    }
}
