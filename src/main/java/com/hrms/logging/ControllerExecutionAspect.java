package com.hrms.logging;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Single-line API execution trace logger capturing:
 * HTTP method, FULL URL (e.g. http://localhost:8080/api/employees/1), controller Class#method,
 * authenticated user, status/outcome, execution time in ms, SQL query count, and N+1 warnings.
 */
@Aspect
@Component
@Order(1)
public class ControllerExecutionAspect {

    private static final Logger apiLog = LoggerFactory.getLogger("com.hrms.API");
    private static final int N_PLUS_ONE_THRESHOLD = 15;
    private static final long SLOW_API_MS = 1000L;

    @Around("within(@org.springframework.web.bind.annotation.RestController *) && execution(* com.hrms..*(..))")
    public Object traceControllerCall(ProceedingJoinPoint pjp) throws Throwable {
        MethodSignature sig = (MethodSignature) pjp.getSignature();
        String className = sig.getDeclaringType().getSimpleName();
        String methodName = sig.getName();
        ApiExecutionContext.setHandler(className, methodName);

        ApiExecutionContext.Context ctx = ApiExecutionContext.get();
        int queriesBefore = ctx != null ? ctx.getQueryCount() : 0;
        long startNanos = System.nanoTime();
        String outcome = "OK";
        try {
            return pjp.proceed();
        } catch (Throwable ex) {
            outcome = "ERROR:" + ex.getClass().getSimpleName();
            throw ex;
        } finally {
            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
            int executedQueries = ctx != null ? (ctx.getQueryCount() - queriesBefore) : 0;
            String url = ctx != null ? ctx.getFullUrl() : "unknown";
            String httpMethod = ctx != null ? ctx.getHttpMethod() : "-";
            String reqId = ctx != null ? ctx.getRequestId() : MDC.get("requestId");
            String ip = ctx != null ? ctx.getClientIp() : MDC.get("clientIp");
            String user = MDC.get("username") != null ? MDC.get("username") : "anon";

            String line = String.format(
                    "API [%s %s] | CLASS=%s#%s | USER=%s | STATUS=%s | TIME=%dms | QUERIES=%d | IP=%s | REQ=%s",
                    httpMethod, url, className, methodName, user, outcome, elapsedMs, executedQueries,
                    ip == null ? "unknown" : ip, reqId == null ? "none" : reqId);

            if (outcome.startsWith("ERROR:")) {
                apiLog.error(line);
            } else if (elapsedMs >= SLOW_API_MS) {
                apiLog.warn("SLOW_API " + line);
            } else {
                apiLog.info(line);
            }

            if (executedQueries >= N_PLUS_ONE_THRESHOLD) {
                apiLog.warn("N_PLUS_ONE_ALERT [{} {}] | CLASS={}#{} executed {} SQL queries in {}ms | REQ={}",
                        httpMethod, url, className, methodName, executedQueries, elapsedMs, reqId);
            }
        }
    }
}
