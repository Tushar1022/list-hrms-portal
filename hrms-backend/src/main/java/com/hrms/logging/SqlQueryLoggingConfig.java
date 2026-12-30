package com.hrms.logging;

import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.orm.jpa.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Intercepts every SQL statement executed by Hibernate and logs it on a single line
 * along with the full API URL, calling controller class/method, and request metadata.
 */
@Configuration
public class SqlQueryLoggingConfig {

    private static final Logger sqlLog = LoggerFactory.getLogger("com.hrms.SQL");
    private static final int MAX_SQL_LENGTH = 500;

    @Bean
    public HibernatePropertiesCustomizer sqlStatementInspectorCustomizer() {
        return props -> props.put("hibernate.session_factory.statement_inspector", new HrmsStatementInspector());
    }

    public static class HrmsStatementInspector implements StatementInspector {
        @Override
        public String inspect(String sql) {
            if (sql == null || sql.isBlank()) return sql;
            String oneLine = sql.replaceAll("\\s+", " ").trim();
            if (oneLine.length() > MAX_SQL_LENGTH) {
                oneLine = oneLine.substring(0, MAX_SQL_LENGTH) + "...[truncated]";
            }

            ApiExecutionContext.Context ctx = ApiExecutionContext.get();
            if (ctx != null) {
                ApiExecutionContext.recordQuery(oneLine);
                sqlLog.info("SQL [{} {}] | CLASS={} | Q#={} | USER={} | REQ={} | IP={} | QUERY=\"{}\"",
                        ctx.getHttpMethod(),
                        ctx.getFullUrl(),
                        ctx.getHandlerSignature(),
                        ctx.getQueryCount(),
                        user(),
                        ctx.getRequestId(),
                        ctx.getClientIp(),
                        oneLine);
            } else {
                // Background / cron / startup query
                sqlLog.info("SQL [BACKGROUND] | USER={} | REQ={} | QUERY=\"{}\"",
                        user(),
                        reqId(),
                        oneLine);
            }
            return sql;
        }

        private String user() {
            String u = MDC.get("username");
            return u == null ? "system" : u;
        }

        private String reqId() {
            String r = MDC.get("requestId");
            return r == null ? "cron" : r;
        }
    }
}
