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
import com.veloxdiag.starter.query.ConnectionPoolMetricsCollector;
import com.veloxdiag.starter.query.JvmMetricsCollector;
import com.veloxdiag.starter.query.SlowQueryExplainCapture;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Configuration
@EnableConfigurationProperties(VeloxDiagProperties.class)
@EnableAsync
@EnableScheduling
public class TelemetryConfig {

    private static final Logger logger = LoggerFactory.getLogger(TelemetryConfig.class);

    @Bean
    public TelemetryClient telemetryClient(VeloxDiagProperties properties) {
        return new TelemetryClient(properties);
    }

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

    @Bean
    public JvmMetricsCollector jvmMetricsCollector(TelemetryClient telemetryClient, VeloxDiagProperties properties) {
        return new JvmMetricsCollector(telemetryClient, properties);
    }

    @Bean
    public ConnectionPoolMetricsCollector connectionPoolMetricsCollector(
            DataSource dataSource, TelemetryClient telemetryClient, VeloxDiagProperties properties) {

        if (!(dataSource instanceof HikariDataSource)) {
            logger.info("[VeloxDiag] DataSource is not a HikariDataSource ({}) — connection pool " +
                    "monitoring disabled for this app.", dataSource.getClass().getName());
            return null;
        }
        return new ConnectionPoolMetricsCollector(dataSource, telemetryClient, properties);
    }
}