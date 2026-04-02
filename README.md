# Internal Banking Transfer System

Hệ thống chuyển tiền nội bộ mô phỏng nghiệp vụ ngân hàng: quản lý **khách hàng**, **tài khoản**, **giao dịch chuyển tiền**, **idempotency**, **sao kê**, **báo cáo phí** và **EOD summary**.  
Backend viết bằng **Spring Boot**, sử dụng **MySQL** làm database.

---

## 1. Kiến trúc & module chính

- **Tầng controller** (`controller`):
  - `CustomerController`: CRUD khách hàng.
  - `AccountController`: CRUD tài khoản, xem tài khoản theo khách hàng.
  - `TransactionController`: chuyển tiền, truy vấn giao dịch, sao kê, báo cáo.
  - `UiController`: trang UI demo (Thymeleaf).
- **Tầng service** (`service`):
  - `CustomerService`: xử lý nghiệp vụ khách hàng (bao gồm cập nhật `customer_type`).
  - `AccountService`: nghiệp vụ liên quan đến tài khoản.
  - `TransactionService`: toàn bộ luồng chuyển tiền, lưu giao dịch SUCCESS/FAILED, báo cáo.
  - `IdempotencyService`: đảm bảo không xử lý trùng giao dịch.
- **Tầng repository** (`repository`):
  - Sử dụng Spring Data JPA cho `Customer`, `Account`, `Transaction`, `IdempotencyKey`.
- **Tầng entity & enum** (`model.entity`, `model.enums`):
  - `Customer`, `Account`, `Transaction`, `IdempotencyKey`, `TransactionStatus`, `TransactionType`, ...
- **Validation & business rules**:
  - `BusinessRulesValidator`: kiểm tra limit/nghiệp vụ, tính phí, rule tài khoản tiết kiệm, v.v.
- **Database scripts** (`src/main/resources/database`):
  - `schema.sql`, `drop_schema.sql`, `insert_mock_data.sql`, script migration/trigger,...

---

## 2. Công nghệ sử dụng

- **Java 17**
- **Spring Boot 4**:
  - `spring-boot-starter-web`
  - `spring-boot-starter-data-jpa`
  - `spring-boot-starter-validation`
  - `spring-boot-starter-thymeleaf`
- **MySQL** (InnoDB, trigger, constraint, optimistic locking)
- **springdoc-openapi-starter-webmvc-ui** (Swagger UI)
- **Maven**
- **JUnit 5**, **Mockito** (unit test)

---

## 3. Cài đặt & chạy dự án

### 3.1. Chuẩn bị môi trường

- Cài đặt **Java 17** và **Maven**.
- Cài **MySQL** (local), tạo user/password.

Chỉnh cấu hình datasource trong `src/main/resources/application.properties`:

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/ibt_system?useSSL=false&serverTimezone=Asia/Ho_Chi_Minh&allowPublicKeyRetrieval=true
spring.datasource.username=root
spring.datasource.password=...
```

### 3.2. Khởi tạo database & dữ liệu mock

Thư mục `src/main/resources/database`:

- **`schema.sql`**: tạo database, bảng, constraint, trigger.
- **`insert_mock_data.sql`**: dữ liệu demo cho `customers`, `accounts`,...
- **`drop_schema.sql`**: xóa toàn bộ schema.
- **Migration khác**: thêm `customer_type`, `fee`, cập nhật trigger cho FAILED transaction.

Chạy (từ thư mục gốc dự án):

```bash
mysql -u root -p < src/main/resources/database/schema.sql
mysql -u root -p < src/main/resources/database/insert_mock_data.sql
```

### 3.3. Build & run

```bash
mvn clean package
mvn spring-boot:run
```

Ứng dụng chạy tại: `http://localhost:8080`

- **Swagger UI**: `http://localhost:8080/swagger-ui.html`
- UI demo (Thymeleaf, nếu có cấu hình): `http://localhost:8080/`

---

## 4. Chức năng & API theo domain

### 4.1. Khách hàng (Customer)

- Quản lý khách hàng: tạo, cập nhật, xem chi tiết, danh sách.
- Trường quan trọng:
  - `customer_type`: `STANDARD` hoặc `VIP`, tự động cập nhật theo tổng số dư.
- API: xem trong group **Customers** trên Swagger UI.

### 4.2. Tài khoản (Account)

- Quản lý tài khoản của khách hàng:
  - Tài khoản giao dịch (`TRANSACTION`)
  - Tài khoản tiết kiệm (`SAVINGS`)
- Rule chính:
  - `SAVINGS` chỉ được giao dịch với `TRANSACTION` cùng khách hàng (cả chiều gửi/nhận).
  - Số dư không được âm (`balance >= 0`).
- API: group **Accounts** trên Swagger UI.

### 4.3. Giao dịch chuyển tiền (Transactions)

Base path: `/api/transactions`

- **POST** `/api/transactions/transfer`  
  Thực hiện chuyển tiền nội bộ.

  Body mẫu:

  ```json
  {
    "fromAccountNumber": "ACC001",
    "toAccountNumber": "ACC002",
    "amount": 1000000,
    "description": "Chuyen tien",
    "idempotencyKey": "unique-key-123"
  }
  ```

- **GET** `/api/transactions/{id}`  
  Lấy chi tiết giao dịch theo ID.

- **GET** `/api/transactions/code/{transactionCode}`  
  Lấy chi tiết giao dịch theo mã giao dịch.

- **GET** `/api/transactions/account/{accountNumber}`  
  Lấy tất cả giao dịch (gửi/nhận) của một tài khoản, sort theo thời gian.

### 4.4. Sao kê giao dịch theo kỳ

- **GET** `/api/transactions/statement`

  **Query params**:

  - `accountNumber`: số tài khoản.
  - `from`: thời gian bắt đầu (ISO datetime, `yyyy-MM-dd'T'HH:mm:ss`).
  - `to`: thời gian kết thúc (ISO datetime).

  **Trả về** `TransactionStatementResponse`:

  - Danh sách `transactions` (TransactionResponse).
  - `totalOutgoingAmount`: tổng số tiền chuyển đi.
  - `totalIncomingAmount`: tổng số tiền nhận.
  - `totalFee`: tổng phí giao dịch tài khoản phải trả.

### 4.5. Báo cáo tổng hợp phí giao dịch

- **GET** `/api/transactions/fee-report`

  **Query params**:

  - `from`: ngày bắt đầu (`yyyy-MM-dd`).
  - `to`: ngày kết thúc (`yyyy-MM-dd`).

  **Trả về** `FeeReportResponse`:

  - `totalTransactions`: số giao dịch `SUCCESS` trong khoảng.
  - `totalAmount`: tổng số tiền giao dịch.
  - `totalFee`: tổng phí đã thu.

### 4.6. Tổng hợp giao dịch cuối ngày (EOD Summary)

- **GET** `/api/transactions/eod-summary`

  **Query params**:

  - `date`: ngày business cần tổng hợp (`yyyy-MM-dd`).

  **Trả về** `EodSummaryResponse`:

  - `totalTransactions`: tổng số giao dịch trong ngày.
  - `successTransactions`: số giao dịch `SUCCESS`.
  - `failedTransactions`: số giao dịch `FAILED`.
  - `totalAmount`: tổng số tiền giao dịch.
  - `totalFee`: tổng phí giao dịch trong ngày.

---

## 5. Business rules chính

- **Phân nhóm khách hàng**:
  - `STANDARD`: mặc định.
  - `VIP`: tổng số dư tất cả tài khoản ≥ 1,000,000,000 VNĐ.
  - Hệ thống tự động cập nhật sau mỗi giao dịch thành công.
- **Phí giao dịch**:
  - STANDARD + TRANSACTION: 0.1% số tiền giao dịch.
  - STANDARD + SAVINGS: 0.05%.
  - VIP: thường được ưu đãi (xem chi tiết trong `BusinessRulesValidator`).
  - Phí trừ từ tài khoản nguồn cùng với số tiền chuyển.
- **Giới hạn giao dịch trong ngày (per account)**:
  - STANDARD: tổng SUCCESS trong ngày ≤ 100,000,000 VNĐ.
  - VIP: tổng SUCCESS trong ngày ≤ 500,000,000 VNĐ.
  - Mỗi giao dịch đơn lẻ phải ≥ 10,000 VNĐ.
- **Tài khoản tiết kiệm (SAVINGS)**:
  - Chỉ được giao dịch với tài khoản TRANSACTION cùng khách hàng.
  - Không cho phép chuyển trực tiếp giữa hai SAVINGS hoặc khác khách hàng.
- **Idempotency & FAILED transactions**:
  - Mỗi request chuyển tiền yêu cầu `idempotencyKey`.
  - Hệ thống lưu cả giao dịch `FAILED` (với trigger hỗ trợ) để phục vụ audit/tra soát.

---

## 6. Testing

- Sử dụng **JUnit 5** + **Mockito** (`spring-boot-starter-test`).
- Ví dụ:
  - `TransactionServiceTest`: test luồng chuyển tiền (số dư, phí, business rules, idempotency).

Chạy toàn bộ test:

```bash
mvn test
```

---

## 7. Hướng dẫn thêm

- Xem file `HELP.md` để tham khảo thêm tài liệu Spring Boot/Maven mặc định.
- Xem `MO_TA_DU_LIEU_VA_NGHIEP_VU.html` để nắm chi tiết mô tả dữ liệu & nghiệp vụ (Vietnamese spec).
