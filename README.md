# Bài 1 - RikkeiPay Assistant: Langfuse + OpenTelemetry Batch Span Processor

## 1. Mục tiêu

Project cấu hình Spring Boot độc lập để:

- tích hợp Spring AI OpenAI;
- bridge Micrometer Tracing -> OpenTelemetry;
- export span bằng OTLP HTTP tới Langfuse;
- dùng `BatchSpanProcessor` bất đồng bộ;
- khi queue đầy, span mới bị bỏ qua thay vì chặn luồng giao dịch;
- cung cấp Actuator và endpoint demo để tạo trace.

## 2. Dependency

`build.gradle` đã bao gồm các dependency theo đề bài:

- spring-boot-starter-web
- spring-boot-starter-actuator
- spring-ai-openai-spring-boot-starter
- micrometer-tracing-bridge-otel
- opentelemetry-exporter-otlp
- com.langfuse:langfuse-java

Langfuse Java hiện có artifact trên Maven Central; version trong project là `0.2.0`.

## 3. Điểm quan trọng về Langfuse hiện tại

Đề bài yêu cầu Docker Compose đúng 3 service: PostgreSQL, ClickHouse và langfuse-server.

Tuy nhiên, tài liệu Langfuse self-hosted hiện tại (v4) yêu cầu thêm Redis/Valkey và S3-compatible object storage/MinIO, và stack chính thức tách web/worker. Vì vậy compose 3-service trong bài được giữ để khớp yêu cầu đề, nhưng không nên gọi đó là cấu hình production/current Langfuse v4 hoàn chỉnh.

Nếu giảng viên yêu cầu chạy Langfuse v4 hiện tại, hãy thay compose bằng official compose và dùng các service PostgreSQL + ClickHouse + Redis/Valkey + MinIO + Langfuse web/worker.

## 4. Basic Auth

Header được tạo trong Java:

`Authorization: Basic base64(publicKey:secretKey)`

Ví dụ:

`pk-lf-demo:sk-lf-demo`

sẽ được Base64 hóa trước khi gửi.

Ngoài Authorization, project gửi:

`x-langfuse-ingestion-version: 4`

để Langfuse v4 ingest trace theo data model mới và hiển thị realtime.

## 5. BatchSpanProcessor và Drop Span

Luồng xử lý:

1. Request tạo span.
2. Khi span kết thúc, span được đưa vào queue RAM.
3. Thread nghiệp vụ không gọi HTTP tới Langfuse trực tiếp.
4. Worker của BatchSpanProcessor gom tối đa `max-export-batch-size` span rồi export.
5. Nếu Langfuse chậm/mất mạng, worker chờ theo `export-timeout`.
6. Nếu queue đã đầy, span mới không được xếp hàng và bị drop.
7. Request giao dịch vẫn tiếp tục thay vì chờ backend tracing.

Cấu hình lab:

- max queue: 2048 spans
- schedule delay: 5000 ms
- batch: 512 spans
- export timeout: 30000 ms

Đây là trade-off cố ý: chấp nhận mất telemetry khi hệ thống quan sát quá tải để bảo vệ đường đi nghiệp vụ.

### Vì sao không được blocking?

Trong hệ thống thanh toán, latency của transaction path quan trọng hơn telemetry. Nếu mỗi request phải chờ network call tới Langfuse:

`Business request -> HTTP Langfuse -> response -> Business response`

thì sự cố Langfuse có thể biến thành sự cố RikkeiPay.

Với batch async:

`Business request -> end span -> enqueue -> trả response`

còn:

`Batch worker -> export Langfuse`

chạy tách khỏi request thread.

Do đó observability phải là "best effort", không được trở thành dependency cứng của transaction path.

## 6. Chạy project

### Bước A - khởi động Langfuse

Nếu dùng compose lab của đề:

`docker compose -f docker-compose-langfuse.yml up -d`

Kiểm tra:

`docker compose -f docker-compose-langfuse.yml ps`

Mở:

`http://localhost:3000`

### Bước B - cấu hình secret

Tạo environment variables từ `.env.example`.

Không commit secret thật lên GitHub.

### Bước C - chạy Spring Boot

Windows:

`gradlew.bat bootRun`

Linux/macOS:

`./gradlew bootRun`

### Bước D - tạo span

Gọi:

`GET http://localhost:8080/api/demo/transaction`

Sau đó mở Langfuse và kiểm tra trace của service `rikkeipay-assistant`.

## 7. Minh chứng console

Không được tự nhận log dưới đây là log đã chạy nếu chưa thực sự chạy trên máy. Đây là mẫu expected log để đối chiếu:

`:: Spring Boot ::`
`Started RikkeiPayTracingApplication`
`Tomcat started on port 8080`
`Started RikkeiPayTracingApplication in ... seconds`

Khi endpoint demo được gọi, có thể kiểm tra trace trong Langfuse UI.

Project này không giả mạo "OTLP connected successfully" bằng một dòng log tĩnh. Nếu cần minh chứng nộp bài, hãy chạy thật và chụp/paste:
- `docker compose ps`
- `docker compose logs langfuse-server`
- console Spring Boot
- trace xuất hiện trong Langfuse.

## 8. GitHub

Tạo một repository riêng, ví dụ:

`rikkeipay-langfuse-tracing-bai1`

Sau đó:

`git init`
`git add .`
`git commit -m "feat: add Langfuse OTEL tracing with non-blocking batch processor"`
`git branch -M main`
`git remote add origin <YOUR_GITHUB_REPOSITORY_URL>`
`git push -u origin main`

Không commit `.env` chứa API key thật.

## 9. Tài liệu tham khảo

- Langfuse OTLP integration: https://langfuse.com/integrations/native/opentelemetry
- Langfuse Spring AI integration: https://langfuse.com/integrations/frameworks/spring-ai
- Langfuse self-hosting: https://langfuse.com/self-hosting
- Langfuse official compose: https://github.com/langfuse/langfuse/blob/main/docker-compose.yml
- Micrometer Tracing OpenTelemetry: https://docs.micrometer.io/tracing/reference/tracers.html
