package com.rikkeipay.tracing;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.exporter.otlp.http.trace.OtlpHttpSpanExporter;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.resources.Resource;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.export.BatchSpanProcessor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.Base64;

@Configuration
public class OtelTracingConfiguration {

    @Bean
    public OtlpHttpSpanExporter langfuseOtlpExporter(
            @Value("${langfuse.otel.endpoint}") String endpoint,
            @Value("${langfuse.otel.public-key}") String publicKey,
            @Value("${langfuse.otel.secret-key}") String secretKey,
            @Value("${langfuse.otel.ingestion-version}") String ingestionVersion) {

        String auth = Base64.getEncoder().encodeToString(
                (publicKey + ":" + secretKey).getBytes(java.nio.charset.StandardCharsets.UTF_8)
        );

        return OtlpHttpSpanExporter.builder()
                .setEndpoint(endpoint)
                .addHeader("Authorization", "Basic " + auth)
                .addHeader("x-langfuse-ingestion-version", ingestionVersion)
                .build();
    }

    @Bean
    public SdkTracerProvider sdkTracerProvider(
            OtlpHttpSpanExporter exporter,
            @Value("${langfuse.otel.batch.max-queue-size}") int maxQueueSize,
            @Value("${langfuse.otel.batch.schedule-delay-ms}") long scheduleDelayMs,
            @Value("${langfuse.otel.batch.max-export-batch-size}") int maxExportBatchSize,
            @Value("${langfuse.otel.batch.export-timeout-ms}") long exportTimeoutMs) {

        BatchSpanProcessor batchProcessor = BatchSpanProcessor.builder(exporter)
                .setMaxQueueSize(maxQueueSize)
                .setScheduleDelay(Duration.ofMillis(scheduleDelayMs))
                .setMaxExportBatchSize(maxExportBatchSize)
                .setExporterTimeout(Duration.ofMillis(exportTimeoutMs))
                .build();

        Resource resource = Resource.getDefault().merge(
                Resource.create(Attributes.builder()
                        .put("service.name", "rikkeipay-assistant")
                        .put("service.version", "1.0.0")
                        .put("deployment.environment", "local")
                        .build())
        );

        return SdkTracerProvider.builder()
                .setResource(resource)
                .addSpanProcessor(batchProcessor)
                .build();
    }

    @Bean
    public OpenTelemetry openTelemetry(SdkTracerProvider tracerProvider) {
        return OpenTelemetrySdk.builder()
                .setTracerProvider(tracerProvider)
                .build();
    }
}
