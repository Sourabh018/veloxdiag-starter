package com.veloxdiag.starter.config;

import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.orm.jpa.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.veloxdiag.starter.query.QueryCountInspector;

/**
 * Wires QueryCountInspector into Hibernate's session factory so it starts
 * counting SQL statements automatically — no changes needed in the
 * consuming app's application.yml.
 *
 * @ConditionalOnClass guards this so apps that don't use JPA/Hibernate at
 * all (and therefore don't have these classes on the classpath) simply
 * skip this configuration instead of failing to start.
 */
@Configuration
@ConditionalOnClass(name = "org.hibernate.resource.jdbc.spi.StatementInspector")
public class HibernateQueryCountConfig {

    @Bean
    public HibernatePropertiesCustomizer queryCountStatementInspectorCustomizer() {
        return (Map<String, Object> hibernateProperties) -> {
            hibernateProperties.put(
                    "hibernate.session_factory.statement_inspector",
                    new QueryCountInspector()
            );
        };
    }
}