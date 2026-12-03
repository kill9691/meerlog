package io.monitor.core.clickhouse;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;

/**
 * ClickHouse 연결.
 *
 * <p>PostgreSQL DataSource는 Spring Boot 자동 구성을 그대로 쓰고, ClickHouse는
 * {@code defaultCandidate = false}로 등록한다. 타입만으로는 주입되지 않으므로
 * JPA·Flyway·자동 구성은 PostgreSQL만 보고, ClickHouse가 필요한 곳은
 * {@link #QUALIFIER}로 명시해서 받는다.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ClickHouseProperties.class)
public class ClickHouseConfig {

    public static final String QUALIFIER = "clickhouse";

    @Bean(destroyMethod = "close", defaultCandidate = false)
    @Qualifier(QUALIFIER)
    public HikariDataSource clickHouseDataSource(ClickHouseProperties props) {
        HikariConfig config = new HikariConfig();
        config.setPoolName("clickhouse");
        config.setJdbcUrl(props.url());   // 드라이버는 URL(jdbc:clickhouse:)로 자동 선택
        config.setUsername(props.username());
        config.setPassword(props.password());
        config.setMaximumPoolSize(5);
        config.setReadOnly(true);   // Core는 ClickHouse를 조회만 한다 (적재는 Collector)
        return new HikariDataSource(config);
    }

    @Bean(defaultCandidate = false)
    @Qualifier(QUALIFIER)
    public JdbcClient clickHouseJdbcClient(@Qualifier(QUALIFIER) DataSource dataSource) {
        return JdbcClient.create(dataSource);
    }
}
