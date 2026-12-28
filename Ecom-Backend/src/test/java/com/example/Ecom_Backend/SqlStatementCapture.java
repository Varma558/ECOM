package com.example.Ecom_Backend;

import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@TestConfiguration
public class SqlStatementCapture {

    private static final List<String> STATEMENTS = new CopyOnWriteArrayList<>();

    public static void clear() {
        STATEMENTS.clear();
    }

    public static List<String> statements() {
        return List.copyOf(STATEMENTS);
    }

    @Bean
    public HibernatePropertiesCustomizer statementInspectorCustomizer() {
        return properties -> properties.put(
                "hibernate.session_factory.statement_inspector",
                (StatementInspector) sql -> {
                    if (sql != null) {
                        STATEMENTS.add(sql);
                    }
                    return sql;
                }
        );
    }
}
