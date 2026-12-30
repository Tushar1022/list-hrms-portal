package com.hrms.logging;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Per-request execution context storing the full API URL, calling controller/method,
 * and executed SQL statements for unified single-line observability logging.
 */
public final class ApiExecutionContext {

    private static final int MAX_CAPTURED_QUERIES = 100;
    private static final ThreadLocal<Context> HOLDER = new ThreadLocal<>();

    private ApiExecutionContext() {
    }

    public static void start(String requestId, String method, String fullUrl, String clientIp) {
        HOLDER.set(new Context(requestId, method, fullUrl, clientIp, System.nanoTime()));
    }

    public static void setHandler(String className, String methodName) {
        Context ctx = HOLDER.get();
        if (ctx != null) {
            ctx.handlerClass = className;
            ctx.handlerMethod = methodName;
        }
    }

    public static void recordQuery(String sql) {
        Context ctx = HOLDER.get();
        if (ctx != null) {
            ctx.queryCount++;
            if (ctx.queries.size() < MAX_CAPTURED_QUERIES) {
                ctx.queries.add(sql);
            }
        }
    }

    public static Context get() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }

    public static final class Context {
        private final String requestId;
        private final String httpMethod;
        private final String fullUrl;
        private final String clientIp;
        private final long startNanos;
        private String handlerClass = "unmapped";
        private String handlerMethod = "-";
        private int queryCount;
        private final List<String> queries = new ArrayList<>();

        Context(String requestId, String httpMethod, String fullUrl, String clientIp, long startNanos) {
            this.requestId = requestId;
            this.httpMethod = httpMethod;
            this.fullUrl = fullUrl;
            this.clientIp = clientIp;
            this.startNanos = startNanos;
        }

        public String getRequestId() { return requestId; }
        public String getHttpMethod() { return httpMethod; }
        public String getFullUrl() { return fullUrl; }
        public String getClientIp() { return clientIp; }
        public long getElapsedMs() { return (System.nanoTime() - startNanos) / 1_000_000L; }
        public String getHandlerClass() { return handlerClass; }
        public String getHandlerMethod() { return handlerMethod; }
        public int getQueryCount() { return queryCount; }
        public List<String> getQueries() { return Collections.unmodifiableList(queries); }
        public String getHandlerSignature() { return handlerClass + "#" + handlerMethod; }
    }
}
