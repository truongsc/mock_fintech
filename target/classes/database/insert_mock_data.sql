-- =====================================================
-- Script tạo dữ liệu Mock cho Customers và Accounts
-- Database: ibt_system
-- =====================================================

USE ibt_system;

-- Tắt safe update mode và foreign key checks tạm thời
SET SQL_SAFE_UPDATES = 0;
SET FOREIGN_KEY_CHECKS = 0;

-- Xóa dữ liệu cũ nếu có
DELETE FROM idempotency_keys;
DELETE FROM transactions;
DELETE FROM accounts;
DELETE FROM customers;

-- Reset AUTO_INCREMENT để bắt đầu từ 1
ALTER TABLE customers AUTO_INCREMENT = 1;
ALTER TABLE accounts AUTO_INCREMENT = 1;
ALTER TABLE transactions AUTO_INCREMENT = 1;
ALTER TABLE idempotency_keys AUTO_INCREMENT = 1;

-- Bật lại kiểm tra foreign key (giữ safe update mode tắt để UPDATE customer_type)
SET FOREIGN_KEY_CHECKS = 1;

-- =====================================================
-- 1. INSERT CUSTOMERS (Khách hàng) - Tất cả ở Hà Nội
-- =====================================================
-- Lưu ý: customer_type sẽ được tự động cập nhật sau khi insert accounts
-- dựa trên tổng số dư (VIP nếu >= 1 tỷ VNĐ)
INSERT INTO customers (full_name, email, phone_number, address, identity_number, status, customer_type, created_at, updated_at) VALUES
('Nguyễn Văn An', 'nguyenvanan@email.com', '0912345678', '123 Phố Lê Lợi, Phường Hàng Bông, Quận Hoàn Kiếm, Hà Nội', '001234567890', 'ACTIVE', 'STANDARD', NOW(), NOW()),
('Trần Thị Bình', 'tranthibinh@email.com', '0912345679', '456 Phố Nguyễn Huệ, Phường Tràng Tiền, Quận Hoàn Kiếm, Hà Nội', '001234567891', 'ACTIVE', 'STANDARD', NOW(), NOW()),
('Lê Văn Cường', 'levancuong@email.com', '0912345680', '789 Phố Trần Hưng Đạo, Phường Cửa Nam, Quận Hoàn Kiếm, Hà Nội', '001234567892', 'ACTIVE', 'STANDARD', NOW(), NOW()),
('Phạm Thị Dung', 'phamthidung@email.com', '0912345681', '321 Phố Điện Biên Phủ, Phường Điện Biên, Quận Ba Đình, Hà Nội', '001234567893', 'ACTIVE', 'STANDARD', NOW(), NOW()),
('Hoàng Văn Em', 'hoangvanem@email.com', '0912345682', '654 Phố Cầu Giấy, Phường Quan Hoa, Quận Cầu Giấy, Hà Nội', '001234567894', 'ACTIVE', 'STANDARD', NOW(), NOW()),
('Võ Thị Phương', 'vothiphuong@email.com', '0912345683', '987 Phố Láng Hạ, Phường Láng Hạ, Quận Đống Đa, Hà Nội', '001234567895', 'ACTIVE', 'STANDARD', NOW(), NOW()),
('Đặng Văn Giang', 'dangvangiang@email.com', '0912345684', '147 Phố Nguyễn Chí Thanh, Phường Ngọc Khánh, Quận Ba Đình, Hà Nội', '001234567896', 'ACTIVE', 'STANDARD', NOW(), NOW()),
('Bùi Thị Hoa', 'buithihoa@email.com', '0912345685', '258 Phố Lý Thường Kiệt, Phường Trần Hưng Đạo, Quận Hoàn Kiếm, Hà Nội', '001234567897', 'ACTIVE', 'STANDARD', NOW(), NOW()),
('Đỗ Văn Hùng', 'dovanhung@email.com', '0912345686', '369 Phố Giải Phóng, Phường Đồng Tâm, Quận Hai Bà Trưng, Hà Nội', '001234567898', 'ACTIVE', 'STANDARD', NOW(), NOW()),
('Ngô Thị Lan', 'ngothilan@email.com', '0912345687', '741 Phố Đinh Tiên Hoàng, Phường Điện Biên, Quận Ba Đình, Hà Nội', '001234567899', 'ACTIVE', 'STANDARD', NOW(), NOW()),
('Vũ Văn Khánh', 'vuvankhanh@email.com', '0912345688', '852 Phố Kim Mã, Phường Kim Mã, Quận Ba Đình, Hà Nội', '001234567900', 'ACTIVE', 'STANDARD', NOW(), NOW()),
('Lý Thị Mai', 'lythimai@email.com', '0912345689', '963 Phố Hoàng Hoa Thám, Phường Liễu Giai, Quận Ba Đình, Hà Nội', '001234567901', 'ACTIVE', 'STANDARD', NOW(), NOW()),
('Hoàng Văn Nam', 'hoangvannam@email.com', '0912345690', '159 Phố Tôn Đức Thắng, Phường Hàng Bột, Quận Đống Đa, Hà Nội', '001234567902', 'ACTIVE', 'STANDARD', NOW(), NOW()),
('Phan Thị Oanh', 'phanthioanh@email.com', '0912345691', '357 Phố Nguyễn Trãi, Phường Khương Trung, Quận Thanh Xuân, Hà Nội', '001234567903', 'ACTIVE', 'STANDARD', NOW(), NOW()),
('Trịnh Văn Phúc', 'trinhvanphuc@email.com', '0912345692', '468 Phố Láng, Phường Láng Thượng, Quận Đống Đa, Hà Nội', '001234567904', 'ACTIVE', 'STANDARD', NOW(), NOW()),
('Đinh Thị Quỳnh', 'dinhthiquynh@email.com', '0912345693', '579 Phố Hoàng Quốc Việt, Phường Nghĩa Đô, Quận Cầu Giấy, Hà Nội', '001234567905', 'ACTIVE', 'STANDARD', NOW(), NOW()),
('Nguyễn Văn Sơn', 'nguyenvanson@email.com', '0912345694', '680 Phố Xuân Thủy, Phường Dịch Vọng, Quận Cầu Giấy, Hà Nội', '001234567906', 'ACTIVE', 'STANDARD', NOW(), NOW()),
('Lê Thị Thanh', 'lethithanh@email.com', '0912345695', '791 Phố Nguyễn Văn Cừ, Phường Ngọc Lâm, Quận Long Biên, Hà Nội', '001234567907', 'ACTIVE', 'STANDARD', NOW(), NOW()),
('Phạm Văn Tuấn', 'phamvantuan@email.com', '0912345696', '802 Phố Nguyễn Xiển, Phường Hạ Đình, Quận Thanh Xuân, Hà Nội', '001234567908', 'ACTIVE', 'STANDARD', NOW(), NOW()),
('Võ Thị Uyên', 'vothiuyen@email.com', '0912345697', '913 Phố Lạc Long Quân, Phường Nghĩa Đô, Quận Cầu Giấy, Hà Nội', '001234567909', 'ACTIVE', 'STANDARD', NOW(), NOW());

-- =====================================================
-- 2. INSERT ACCOUNTS (Tài khoản)
-- =====================================================
-- Mỗi customer có ít nhất 1 tài khoản giao dịch (TRANSACTION)
-- Một số customer có thêm tài khoản tiết kiệm (SAVINGS)

-- Customer 1: Nguyễn Văn An - 2 tài khoản (1 TRANSACTION, 1 SAVINGS)
INSERT INTO accounts (account_number, customer_id, balance, status, account_type, created_at, updated_at, version) VALUES
('ACC001', 1, 50000000.00, 'ACTIVE', 'TRANSACTION', NOW(), NOW(), 0),
('ACC002', 1, 100000000.00, 'ACTIVE', 'SAVINGS', NOW(), NOW(), 0);

-- Customer 2: Trần Thị Bình - 1 tài khoản (TRANSACTION)
INSERT INTO accounts (account_number, customer_id, balance, status, account_type, created_at, updated_at, version) VALUES
('ACC003', 2, 25000000.00, 'ACTIVE', 'TRANSACTION', NOW(), NOW(), 0);

-- Customer 3: Lê Văn Cường - 2 tài khoản (1 TRANSACTION, 1 SAVINGS)
INSERT INTO accounts (account_number, customer_id, balance, status, account_type, created_at, updated_at, version) VALUES
('ACC004', 3, 75000000.00, 'ACTIVE', 'TRANSACTION', NOW(), NOW(), 0),
('ACC005', 3, 200000000.00, 'ACTIVE', 'SAVINGS', NOW(), NOW(), 0);

-- Customer 4: Phạm Thị Dung - 1 tài khoản (TRANSACTION)
INSERT INTO accounts (account_number, customer_id, balance, status, account_type, created_at, updated_at, version) VALUES
('ACC006', 4, 15000000.00, 'ACTIVE', 'TRANSACTION', NOW(), NOW(), 0);

-- Customer 5: Hoàng Văn Em - 2 tài khoản (1 TRANSACTION, 1 SAVINGS)
INSERT INTO accounts (account_number, customer_id, balance, status, account_type, created_at, updated_at, version) VALUES
('ACC007', 5, 30000000.00, 'ACTIVE', 'TRANSACTION', NOW(), NOW(), 0),
('ACC008', 5, 50000000.00, 'ACTIVE', 'SAVINGS', NOW(), NOW(), 0);

-- Customer 6: Võ Thị Phương - 1 tài khoản (TRANSACTION)
INSERT INTO accounts (account_number, customer_id, balance, status, account_type, created_at, updated_at, version) VALUES
('ACC009', 6, 45000000.00, 'ACTIVE', 'TRANSACTION', NOW(), NOW(), 0);

-- Customer 7: Đặng Văn Giang - 2 tài khoản (1 TRANSACTION, 1 SAVINGS)
INSERT INTO accounts (account_number, customer_id, balance, status, account_type, created_at, updated_at, version) VALUES
('ACC010', 7, 60000000.00, 'ACTIVE', 'TRANSACTION', NOW(), NOW(), 0),
('ACC011', 7, 150000000.00, 'ACTIVE', 'SAVINGS', NOW(), NOW(), 0);

-- Customer 8: Bùi Thị Hoa - 1 tài khoản (TRANSACTION)
INSERT INTO accounts (account_number, customer_id, balance, status, account_type, created_at, updated_at, version) VALUES
('ACC012', 8, 20000000.00, 'ACTIVE', 'TRANSACTION', NOW(), NOW(), 0);

-- Customer 9: Đỗ Văn Hùng - 2 tài khoản (1 TRANSACTION, 1 SAVINGS) - VIP (tổng >= 1 tỷ)
INSERT INTO accounts (account_number, customer_id, balance, status, account_type, created_at, updated_at, version) VALUES
('ACC013', 9, 80000000.00, 'ACTIVE', 'TRANSACTION', NOW(), NOW(), 0),
('ACC014', 9, 950000000.00, 'ACTIVE', 'SAVINGS', NOW(), NOW(), 0);

-- Customer 10: Ngô Thị Lan - 1 tài khoản (TRANSACTION)
INSERT INTO accounts (account_number, customer_id, balance, status, account_type, created_at, updated_at, version) VALUES
('ACC015', 10, 35000000.00, 'ACTIVE', 'TRANSACTION', NOW(), NOW(), 0);

-- Customer 11: Vũ Văn Khánh - 2 tài khoản (1 TRANSACTION, 1 SAVINGS)
INSERT INTO accounts (account_number, customer_id, balance, status, account_type, created_at, updated_at, version) VALUES
('ACC016', 11, 55000000.00, 'ACTIVE', 'TRANSACTION', NOW(), NOW(), 0),
('ACC017', 11, 120000000.00, 'ACTIVE', 'SAVINGS', NOW(), NOW(), 0);

-- Customer 12: Lý Thị Mai - 1 tài khoản (TRANSACTION)
INSERT INTO accounts (account_number, customer_id, balance, status, account_type, created_at, updated_at, version) VALUES
('ACC018', 12, 40000000.00, 'ACTIVE', 'TRANSACTION', NOW(), NOW(), 0);

-- Customer 13: Hoàng Văn Nam - 2 tài khoản (1 TRANSACTION, 1 SAVINGS)
INSERT INTO accounts (account_number, customer_id, balance, status, account_type, created_at, updated_at, version) VALUES
('ACC019', 13, 65000000.00, 'ACTIVE', 'TRANSACTION', NOW(), NOW(), 0),
('ACC020', 13, 180000000.00, 'ACTIVE', 'SAVINGS', NOW(), NOW(), 0);

-- Customer 14: Phan Thị Oanh - 1 tài khoản (TRANSACTION)
INSERT INTO accounts (account_number, customer_id, balance, status, account_type, created_at, updated_at, version) VALUES
('ACC021', 14, 28000000.00, 'ACTIVE', 'TRANSACTION', NOW(), NOW(), 0);

-- Customer 15: Trịnh Văn Phúc - 2 tài khoản (1 TRANSACTION, 1 SAVINGS) - VIP (tổng >= 1 tỷ)
INSERT INTO accounts (account_number, customer_id, balance, status, account_type, created_at, updated_at, version) VALUES
('ACC022', 15, 72000000.00, 'ACTIVE', 'TRANSACTION', NOW(), NOW(), 0),
('ACC023', 15, 950000000.00, 'ACTIVE', 'SAVINGS', NOW(), NOW(), 0);

-- Customer 16: Đinh Thị Quỳnh - 1 tài khoản (TRANSACTION)
INSERT INTO accounts (account_number, customer_id, balance, status, account_type, created_at, updated_at, version) VALUES
('ACC024', 16, 33000000.00, 'ACTIVE', 'TRANSACTION', NOW(), NOW(), 0);

-- Customer 17: Nguyễn Văn Sơn - 2 tài khoản (1 TRANSACTION, 1 SAVINGS)
INSERT INTO accounts (account_number, customer_id, balance, status, account_type, created_at, updated_at, version) VALUES
('ACC025', 17, 58000000.00, 'ACTIVE', 'TRANSACTION', NOW(), NOW(), 0),
('ACC026', 17, 140000000.00, 'ACTIVE', 'SAVINGS', NOW(), NOW(), 0);

-- Customer 18: Lê Thị Thanh - 1 tài khoản (TRANSACTION)
INSERT INTO accounts (account_number, customer_id, balance, status, account_type, created_at, updated_at, version) VALUES
('ACC027', 18, 42000000.00, 'ACTIVE', 'TRANSACTION', NOW(), NOW(), 0);

-- Customer 19: Phạm Văn Tuấn - 2 tài khoản (1 TRANSACTION, 1 SAVINGS)
INSERT INTO accounts (account_number, customer_id, balance, status, account_type, created_at, updated_at, version) VALUES
('ACC028', 19, 68000000.00, 'ACTIVE', 'TRANSACTION', NOW(), NOW(), 0),
('ACC029', 19, 160000000.00, 'ACTIVE', 'SAVINGS', NOW(), NOW(), 0);

-- Customer 20: Võ Thị Uyên - 1 tài khoản (TRANSACTION)
INSERT INTO accounts (account_number, customer_id, balance, status, account_type, created_at, updated_at, version) VALUES
('ACC030', 20, 38000000.00, 'ACTIVE', 'TRANSACTION', NOW(), NOW(), 0);

-- =====================================================
-- 3. CẬP NHẬT CUSTOMER_TYPE DỰA TRÊN TỔNG SỐ DƯ
-- VIP: Tổng số dư >= 1,000,000,000 VNĐ (1 tỷ)
-- STANDARD: Tổng số dư < 1 tỷ
-- =====================================================
-- Tắt safe update mode tạm thời để cho phép UPDATE với subquery
SET SQL_SAFE_UPDATES = 0;

UPDATE customers c
SET customer_type = 'VIP'
WHERE c.id IN (
    SELECT customer_id
    FROM (
        SELECT a.customer_id, COALESCE(SUM(a.balance), 0) as total_balance
        FROM accounts a
        GROUP BY a.customer_id
        HAVING total_balance >= 1000000000.00
    ) AS vip_customers
);

-- Đảm bảo các khách hàng không đủ điều kiện VIP là STANDARD
UPDATE customers c
SET customer_type = 'STANDARD'
WHERE c.id IN (
    SELECT customer_id
    FROM (
        SELECT a.customer_id, COALESCE(SUM(a.balance), 0) as total_balance
        FROM accounts a
        GROUP BY a.customer_id
        HAVING total_balance < 1000000000.00
    ) AS standard_customers
);

-- Bật lại safe update mode
SET SQL_SAFE_UPDATES = 1;

-- =====================================================
-- Tổng kết:
-- - 20 customers (tất cả ở Hà Nội)
--   + 2 VIP customers (Customer 9: Đỗ Văn Hùng, Customer 15: Trịnh Văn Phúc)
--   + 18 STANDARD customers
-- - 30 accounts (20 TRANSACTION, 10 SAVINGS)
-- - Tổng số dư: ~4,000,000,000 VNĐ
-- =====================================================

