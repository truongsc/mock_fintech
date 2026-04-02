-- =====================================================
-- Script tạo Database cho Hệ thống Chuyển tiền Nội bộ
-- Database: ibt_system
-- =====================================================

-- Tạo database nếu chưa tồn tại
CREATE DATABASE IF NOT EXISTS ibt_system 
    CHARACTER SET utf8mb4 
    COLLATE utf8mb4_unicode_ci;

USE ibt_system;

-- =====================================================
-- 1. Bảng CUSTOMERS (Khách hàng)
-- =====================================================
CREATE TABLE IF NOT EXISTS customers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(100) NOT NULL UNIQUE,
    phone_number VARCHAR(20) NOT NULL UNIQUE,
    address VARCHAR(200),
    identity_number VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    customer_type VARCHAR(20) NOT NULL DEFAULT 'STANDARD',
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    INDEX idx_email (email),
    INDEX idx_phone_number (phone_number),
    INDEX idx_status (status),
    INDEX idx_identity_number (identity_number),
    INDEX idx_customer_type (customer_type),
    CHECK (customer_type IN ('STANDARD', 'VIP'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =====================================================
-- 2. Bảng ACCOUNTS (Tài khoản)
-- =====================================================
CREATE TABLE IF NOT EXISTS accounts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_number VARCHAR(20) NOT NULL UNIQUE,
    customer_id BIGINT NOT NULL,
    balance DECIMAL(19, 2) NOT NULL DEFAULT 0.00,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    account_type VARCHAR(20) NOT NULL DEFAULT 'TRANSACTION',
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    FOREIGN KEY (customer_id) REFERENCES customers(id) ON DELETE CASCADE,
    INDEX idx_customer_id (customer_id),
    INDEX idx_account_number (account_number),
    INDEX idx_status (status),
    INDEX idx_account_type (account_type),
    CHECK (balance >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =====================================================
-- 3. Bảng TRANSACTIONS (Giao dịch chính - SUCCESS/PENDING)
-- =====================================================
CREATE TABLE IF NOT EXISTS transactions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    transaction_code VARCHAR(50) NOT NULL UNIQUE,
    from_account_id BIGINT NOT NULL,
    to_account_id BIGINT NOT NULL,
    amount DECIMAL(19, 2) NOT NULL,
    fee DECIMAL(19, 2) NOT NULL DEFAULT 0.00,
    type VARCHAR(20) NOT NULL DEFAULT 'TRANSFER',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    description VARCHAR(500),
    failure_reason VARCHAR(1000),
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    processed_at DATETIME NOT NULL,
    idempotency_key VARCHAR(100),
    version BIGINT NOT NULL DEFAULT 0,
    FOREIGN KEY (from_account_id) REFERENCES accounts(id) ON DELETE RESTRICT,
    FOREIGN KEY (to_account_id) REFERENCES accounts(id) ON DELETE RESTRICT,
    INDEX idx_from_account (from_account_id),
    INDEX idx_to_account (to_account_id),
    INDEX idx_status (status),
    INDEX idx_created_at (created_at),
    INDEX idx_transaction_code (transaction_code),
    INDEX idx_idempotency_key (idempotency_key),
    INDEX idx_type (type),
    CHECK (amount > 0),
    CHECK (fee >= 0),
    CHECK (from_account_id != to_account_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =====================================================
-- Trigger: Kiểm tra tài khoản tiết kiệm chỉ giao dịch với tài khoản giao dịch cùng customer
-- =====================================================
DELIMITER $$

CREATE TRIGGER before_transaction_insert
BEFORE INSERT ON transactions
FOR EACH ROW
BEGIN
    DECLARE from_account_type VARCHAR(20);
    DECLARE to_account_type VARCHAR(20);
    DECLARE from_customer_id BIGINT;
    DECLARE to_customer_id BIGINT;
    
    -- Bỏ qua kiểm tra business rules nếu status là FAILED
    -- Cho phép lưu transaction FAILED để audit, ngay cả khi vi phạm business rules
    IF NEW.status != 'FAILED' THEN
        -- Lấy thông tin tài khoản nguồn
        SELECT account_type, customer_id 
        INTO from_account_type, from_customer_id
        FROM accounts 
        WHERE id = NEW.from_account_id;
        
        -- Lấy thông tin tài khoản đích
        SELECT account_type, customer_id 
        INTO to_account_type, to_customer_id
        FROM accounts 
        WHERE id = NEW.to_account_id;
        
        -- Kiểm tra: Nếu tài khoản nguồn là SAVINGS
        IF from_account_type = 'SAVINGS' THEN
            -- Tài khoản đích phải là TRANSACTION và cùng customer
            IF to_account_type != 'TRANSACTION' OR from_customer_id != to_customer_id THEN
                SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Tài khoản tiết kiệm chỉ có thể chuyển tiền đến tài khoản giao dịch của cùng khách hàng';
            END IF;
        END IF;
        
        -- Kiểm tra: Nếu tài khoản đích là SAVINGS
        IF to_account_type = 'SAVINGS' THEN
            -- Tài khoản nguồn phải là TRANSACTION và cùng customer
            IF from_account_type != 'TRANSACTION' OR from_customer_id != to_customer_id THEN
                SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Tài khoản tiết kiệm chỉ có thể nhận tiền từ tài khoản giao dịch của cùng khách hàng';
            END IF;
        END IF;
    END IF;
END$$

-- Trigger cho UPDATE - cho phép update status thành FAILED
CREATE TRIGGER before_transaction_update
BEFORE UPDATE ON transactions
FOR EACH ROW
BEGIN
    DECLARE from_account_type VARCHAR(20);
    DECLARE to_account_type VARCHAR(20);
    DECLARE from_customer_id BIGINT;
    DECLARE to_customer_id BIGINT;
    
    -- Bỏ qua kiểm tra nếu status đang được update thành FAILED hoặc đã là FAILED
    -- Cho phép update status thành FAILED để audit, ngay cả khi vi phạm business rules
    IF NEW.status != 'FAILED' AND OLD.status != 'FAILED' THEN
        -- Chỉ kiểm tra nếu from_account_id hoặc to_account_id thay đổi
        IF NEW.from_account_id != OLD.from_account_id OR NEW.to_account_id != OLD.to_account_id THEN
            -- Lấy thông tin tài khoản nguồn
            SELECT account_type, customer_id 
            INTO from_account_type, from_customer_id
            FROM accounts 
            WHERE id = NEW.from_account_id;
            
            -- Lấy thông tin tài khoản đích
            SELECT account_type, customer_id 
            INTO to_account_type, to_customer_id
            FROM accounts 
            WHERE id = NEW.to_account_id;
            
            -- Kiểm tra: Nếu tài khoản nguồn là SAVINGS
            IF from_account_type = 'SAVINGS' THEN
                -- Tài khoản đích phải là TRANSACTION và cùng customer
                IF to_account_type != 'TRANSACTION' OR from_customer_id != to_customer_id THEN
                    SIGNAL SQLSTATE '45000'
                    SET MESSAGE_TEXT = 'Tài khoản tiết kiệm chỉ có thể chuyển tiền đến tài khoản giao dịch của cùng khách hàng';
                END IF;
            END IF;
            
            -- Kiểm tra: Nếu tài khoản đích là SAVINGS
            IF to_account_type = 'SAVINGS' THEN
                -- Tài khoản nguồn phải là TRANSACTION và cùng customer
                IF from_account_type != 'TRANSACTION' OR from_customer_id != to_customer_id THEN
                    SIGNAL SQLSTATE '45000'
                    SET MESSAGE_TEXT = 'Tài khoản tiết kiệm chỉ có thể nhận tiền từ tài khoản giao dịch của cùng khách hàng';
                END IF;
            END IF;
        END IF;
    END IF;
END$$

DELIMITER ;

-- =====================================================
-- 4. Bảng IDEMPOTENCY_KEYS (Khóa Idempotency)
-- =====================================================
CREATE TABLE IF NOT EXISTS idempotency_keys (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    key_value VARCHAR(100) NOT NULL UNIQUE,
    transaction_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL,
    expires_at DATETIME NOT NULL,
    FOREIGN KEY (transaction_id) REFERENCES transactions(id) ON DELETE CASCADE,
    INDEX idx_key_value (key_value),
    INDEX idx_transaction_id (transaction_id),
    INDEX idx_expires_at (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =====================================================
-- Thêm comment cho các bảng
-- =====================================================
ALTER TABLE customers COMMENT = 'Bảng lưu thông tin khách hàng';
ALTER TABLE accounts COMMENT = 'Bảng lưu thông tin tài khoản';
ALTER TABLE transactions COMMENT = 'Bảng lưu thông tin giao dịch chuyển tiền (PENDING/SUCCESS/FAILED)';
ALTER TABLE idempotency_keys COMMENT = 'Bảng lưu idempotency keys để đảm bảo không xử lý trùng transaction';

