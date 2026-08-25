# Phân tích kỹ thuật - Drop Span và Non-blocking Tracing

## 1. Kiến trúc

RikkeiPay có hai đường xử lý:

- Transaction path: request -> nghiệp vụ thanh toán -> response.
- Observability path: span -> queue RAM -> batch worker -> OTLP HTTP -> Langfuse.

Hai đường này không được khóa lẫn nhau.

## 2. BatchSpanProcessor

`BatchSpanProcessor` không gửi từng span ngay khi span kết thúc. Nó đưa span vào bộ đệm và worker nền sẽ định kỳ lấy batch để export.

Các tham số chính:

- `maxQueueSize`: giới hạn số span có thể nằm trong RAM.
- `scheduleDelay`: thời gian tối đa chờ trước khi export batch.
- `maxExportBatchSize`: số span tối đa trong một lần export.
- `exportTimeout`: giới hạn thời gian một lần export.

## 3. Cơ chế Drop Span

Khi queue còn chỗ:

`span -> queue.offer(span) -> worker export`

Khi queue đầy:

`span -> queue.offer(span) == false -> span bị bỏ`

Điểm quan trọng là request thread không phải chờ queue có chỗ trống. Đây là cơ chế backpressure theo hướng "lossy telemetry".

Mất một span không đồng nghĩa mất giao dịch. Dữ liệu nghiệp vụ vẫn phải được xử lý bởi database/transaction layer riêng.

## 4. Vì sao Drop Span tốt hơn Blocking?

Giả sử Langfuse bị mất mạng trong 60 giây.

Nếu tracing blocking, hàng nghìn request có thể cùng chờ network timeout. Điều này tạo ra:

- tăng thread contention;
- tăng latency;
- cạn connection/thread pool;
- cascading failure;
- có thể làm hệ thống thanh toán không phản hồi.

Nếu tracing non-blocking:

- request vẫn xử lý nghiệp vụ;
- batch worker chịu timeout;
- queue có giới hạn;
- khi queue đầy, telemetry bị giảm chất lượng;
- hệ thống chính vẫn hoạt động.

Đây là nguyên tắc "observability must fail open".

## 5. Trade-off

Non-blocking không có nghĩa là không mất dữ liệu tracing.

Trade-off là:

`Availability/latency của business > completeness của telemetry`

Trong ngân hàng, điều này hợp lý hơn việc hy sinh transaction path để bảo vệ hệ thống giám sát.

## 6. Điều chỉnh queue

Queue quá nhỏ:
- drop span sớm;
- ít RAM;
- bảo vệ tốt hơn.

Queue quá lớn:
- giảm drop khi backend chậm;
- nhưng tiêu thụ RAM nhiều hơn;
- có thể làm tăng áp lực GC.

Vì vậy phải theo dõi số lượng dropped spans, export failures, queue saturation và JVM memory.

## 7. Kết luận

Cấu hình của bài dùng:

- 2048 queue
- 512 span/batch
- 5 giây schedule delay
- 30 giây export timeout

Mục tiêu là giữ transaction path không phụ thuộc đồng bộ vào Langfuse.

Nếu Langfuse chết, hệ thống có thể mất một phần telemetry nhưng không nên làm mất hoặc treo giao dịch.
