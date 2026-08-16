package com.veloxdiag.starter.config;

import java.util.concurrent.Executor;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import javax.sql.DataSource;

import com.veloxdiag.starter.client.TelemetryClient;
import com.veloxdiag.starter.filter.TelemetryFilter;
import com.veloxdiag.starter.properties.VeloxDiagProperties;
import com.veloxdiag.starter.query.JvmMetricsCollector;
import com.veloxdiag.starter.query.SlowQueryExplainCapture;

@Configuration
@EnableConfigurationProperties(VeloxDiagProperties.class)
@EnableAsync
@EnableScheduling
public class TelemetryConfig {

    @Bean
    public TelemetryClient telemetryClient(VeloxDiagProperties properties) {
        return new TelemetryClient(properties);
    }

    // DataSource here is the consuming app's (CET_CELL's) own primary
    // DataSource bean, autowired by Spring Boot's autoconfiguration -- this
    // is the same connection pool CET_CELL's Hibernate/JPA already uses, not
    // a new one VeloxDiag creates. If the consuming app has no DataSource
    // (e.g. no DB at all), Spring will fail to wire this bean; that's
    // acceptable since EXPLAIN capture is meaningless without a database.
    @Bean
    public SlowQueryExplainCapture slowQueryExplainCapture(
            DataSource dataSource,
            TelemetryClient telemetryClient,
            VeloxDiagProperties properties) {

        return new SlowQueryExplainCapture(dataSource, telemetryClient, properties);
    }

    @Bean
    public FilterRegistrationBean<TelemetryFilter> telemetryFilter(
            TelemetryClient telemetryClient,
            VeloxDiagProperties properties,
            SlowQueryExplainCapture slowQueryExplainCapture) {

        FilterRegistrationBean<TelemetryFilter> registrationBean =
                new FilterRegistrationBean<>();

        registrationBean.setFilter(
                new TelemetryFilter(telemetryClient, properties, slowQueryExplainCapture));

        registrationBean.addUrlPatterns("/*");

        registrationBean.setOrder(1);

        return registrationBean;
    }

    @Bean(name = "telemetryTaskExecutor")
    public Executor telemetryTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("veloxdiag-telemetry-");
        executor.initialize();
        return executor;
    }

    // @EnableScheduling above drives this bean's @Scheduled method
    // (JvmMetricsCollector.reportSafely). A consuming app that already has
    // its own @EnableScheduling elsewhere is unaffected — Spring treats
    // repeated @EnableScheduling as idempotent, not a conflict.
    @Bean
    public JvmMetricsCollector jvmMetricsCollector(TelemetryClient telemetryClient, VeloxDiagProperties properties) {
        return new JvmMetricsCollector(telemetryClient, properties);
    }
}