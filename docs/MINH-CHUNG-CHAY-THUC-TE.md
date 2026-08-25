# Minh chứng chạy thực tế

## Lưu ý

File này là template để nộp minh chứng. Không ghi "đã thành công" nếu chưa chạy thật.

### 1. Docker

Lệnh:

`docker compose -f docker-compose-langfuse.yml up -d`

Paste kết quả thật:

```text
PASTE_OUTPUT_HERE
```

### 2. Docker services

```text
PASTE_OUTPUT_OF:
docker compose -f docker-compose-langfuse.yml ps
```

### 3. Spring Boot startup

```text
PASTE_REAL_SPRING_BOOT_CONSOLE_HERE
```

### 4. Gọi endpoint tạo span

```text
GET http://localhost:8080/api/demo/transaction
```

Kết quả mong đợi:

```text
RikkeiPay transaction processed with tracing enabled.
```

### 5. Xác nhận OTLP/Langfuse

Paste log thực tế từ ứng dụng/Langfuse hoặc ảnh màn hình trace trong Langfuse:

```text
PASTE_REAL_OTLP_CONFIRMATION_HERE
```

### 6. Ảnh minh chứng nên có

1. Docker Desktop hoặc `docker compose ps`.
2. Console Spring Boot có `Started RikkeiPayTracingApplication`.
3. Browser/Postman gọi `/api/demo/transaction`.
4. Langfuse UI hiển thị trace `rikkeipay-assistant`.
