package com.tmobile.inventory.observability;

import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.util.StopWatch;

import java.util.concurrent.TimeUnit;

@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class LoggingAspect {

    private final MeterRegistry meterRegistry;

    /**
     * Wraps every @Service method to record latency to logs and Micrometer.
     */
    @Around("within(@org.springframework.stereotype.Service *)")
    public Object timeService(ProceedingJoinPoint pjp) throws Throwable {
        var stopWatch = new StopWatch();
        var signature = pjp.getSignature().toShortString();
        stopWatch.start();
        try {
            return pjp.proceed();
        } finally {
            stopWatch.stop();
            var elapsedMs = stopWatch.getTotalTimeMillis();
            meterRegistry.timer("inventory.service.latency",
                "operation", signature).record(elapsedMs, TimeUnit.MILLISECONDS);
            log.debug("op={} durationMs={}", signature, elapsedMs);
        }
    }
}
