package techlab.Mock.Fintech.Project.validation;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import techlab.Mock.Fintech.Project.model.entity.Account;
import techlab.Mock.Fintech.Project.model.entity.Customer;
import techlab.Mock.Fintech.Project.model.entity.Transaction;
import techlab.Mock.Fintech.Project.model.enums.TransactionType;

import java.math.BigDecimal;

/**
 * Class chứa các business rules validation cho hệ thống chuyển tiền
 */
@Component
@Slf4j
public class BusinessRulesValidator {
    
    // Các hằng số business rules cho chuyển tiền nội bộ
    // MIN: Áp dụng cho TỪNG GIAO DỊCH RIÊNG LẺ
    public static final BigDecimal MIN_TRANSFER_AMOUNT = new BigDecimal("10000.00");  // Số tiền tối thiểu cho 1 giao dịch
    
    // MAX: Áp dụng cho TỔNG GIÁ TRỊ GIAO DỊCH TRONG NGÀY
    public static final BigDecimal MAX_TRANSFER_AMOUNT_STANDARD = new BigDecimal("100000000.00");  // Tổng số tiền giao dịch tối đa trong 1 ngày (STANDARD)
    public static final BigDecimal MAX_TRANSFER_AMOUNT_VIP = new BigDecimal("500000000.00");  // Tổng số tiền giao dịch tối đa trong 1 ngày (VIP)
    
    // Phí giao dịch theo loại khách hàng và tài khoản
    // STANDARD: TRANSACTION = 0.1%, SAVINGS = 0.05%
    // VIP: Tất cả = 0.01%
    public static final BigDecimal FEE_RATE_STANDARD_TRANSACTION = new BigDecimal("0.001");  // 0.1%
    public static final BigDecimal FEE_RATE_STANDARD_SAVINGS = new BigDecimal("0.0005");  // 0.05%
    public static final BigDecimal FEE_RATE_VIP = new BigDecimal("0.0001");  // VIP: 0.01%
    
    /**
     * Validate tất cả business rules cho transaction
     * 
     * @param transaction Transaction cần validate
     * @param dailyTransactionTotal Tổng số tiền đã giao dịch trong ngày của tài khoản nguồn (từ các transaction SUCCESS)
     * @throws BusinessRuleException nếu vi phạm business rule
     */
    public void validateTransaction(Transaction transaction, BigDecimal dailyTransactionTotal) throws BusinessRuleException {
        validateAmount(transaction.getAmount(), transaction.getType());
        validateSelfTransfer(transaction);
        validateAccountStatus(transaction);
        validateBalance(transaction);
        validateSavingsAccountRules(transaction);
        validateDailyTransactionLimit(transaction, dailyTransactionTotal);
    }
    
    /**
     * Validate tất cả business rules cho transaction (không kiểm tra daily limit)
     * Sử dụng khi chưa có dailyTransactionTotal
     * 
     * @param transaction Transaction cần validate
     * @throws BusinessRuleException nếu vi phạm business rule
     */
    public void validateTransaction(Transaction transaction) throws BusinessRuleException {
        validateAmount(transaction.getAmount(), transaction.getType());
        validateSelfTransfer(transaction);
        validateAccountStatus(transaction);
        validateBalance(transaction);
        validateSavingsAccountRules(transaction);
    }
    
    /**
     * Kiểm tra số dư có đủ để thực hiện chuyển tiền không
     * 
     * @param transaction Transaction cần kiểm tra
     * @throws BusinessRuleException nếu số dư không đủ
     */
    public void validateBalance(Transaction transaction) throws BusinessRuleException {
        Account fromAccount = transaction.getFromAccount();
        if (fromAccount == null) {
            throw new BusinessRuleException("From account không được để trống");
        }
        
        if (!fromAccount.hasSufficientBalance(transaction.getAmount())) {
            throw new BusinessRuleException(
                String.format("Số dư không đủ. Số dư hiện tại: %s, Số tiền cần: %s",
                    fromAccount.getBalance(), transaction.getAmount())
            );
        }
        
        if (!fromAccount.canWithdraw(transaction.getAmount())) {
            throw new BusinessRuleException(
                String.format("Không thể chuyển tiền. Tài khoản không ở trạng thái ACTIVE hoặc số dư không đủ")
            );
        }
    }
    
    /**
     * Kiểm tra không cho phép chuyển tiền cho chính mình (self-transfer)
     * 
     * @param transaction Transaction cần kiểm tra
     * @throws BusinessRuleException nếu là self-transfer
     */
    public void validateSelfTransfer(Transaction transaction) throws BusinessRuleException {
        if (transaction.isSelfTransfer()) {
            throw new BusinessRuleException(
                "Không được phép chuyển tiền cho chính tài khoản của mình"
            );
        }
    }
    
    /**
     * Kiểm tra số tiền tối thiểu cho từng giao dịch
     * 
     * Lưu ý: MIN chỉ áp dụng cho TỪNG GIAO DỊCH RIÊNG LẺ.
     * Mỗi giao dịch phải có số tiền >= MIN_TRANSFER_AMOUNT
     * MAX được kiểm tra ở validateDailyTransactionLimit() (tổng trong ngày)
     * 
     * @param amount Số tiền của giao dịch hiện tại cần kiểm tra
     * @param type Loại transaction (chỉ có TRANSFER)
     * @throws BusinessRuleException nếu số tiền không hợp lệ
     */
    public void validateAmount(BigDecimal amount, TransactionType type) throws BusinessRuleException {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessRuleException("Số tiền phải lớn hơn 0");
        }
        
        if (amount.compareTo(MIN_TRANSFER_AMOUNT) < 0) {
            throw new BusinessRuleException(
                String.format("Số tiền tối thiểu cho mỗi giao dịch là %s", MIN_TRANSFER_AMOUNT)
            );
        }
    }
    
    /**
     * Kiểm tra trạng thái của các tài khoản có hợp lệ không
     * 
     * @param transaction Transaction cần kiểm tra
     * @throws BusinessRuleException nếu tài khoản không hợp lệ
     */
    public void validateAccountStatus(Transaction transaction) throws BusinessRuleException {
        Account fromAccount = transaction.getFromAccount();
        if (fromAccount == null) {
            throw new BusinessRuleException("From account không được để trống");
        }
        
        if (fromAccount.getStatus() != Account.AccountStatus.ACTIVE) {
            throw new BusinessRuleException(
                String.format("Tài khoản nguồn không ở trạng thái ACTIVE. Trạng thái hiện tại: %s",
                    fromAccount.getStatus())
            );
        }
        
        Account toAccount = transaction.getToAccount();
        if (toAccount == null) {
            throw new BusinessRuleException("To account không được để trống");
        }
        
        if (toAccount.getStatus() != Account.AccountStatus.ACTIVE) {
            throw new BusinessRuleException(
                String.format("Tài khoản đích không ở trạng thái ACTIVE. Trạng thái hiện tại: %s",
                    toAccount.getStatus())
            );
        }
    }
    
    /**
     * Kiểm tra quy tắc tài khoản tiết kiệm:
     * - Tài khoản tiết kiệm chỉ có thể giao dịch với tài khoản giao dịch của cùng customer
     * 
     * Lưu ý: Method này cần Account.getCustomer() đã được load.
     * Khi query Account từ repository, nên sử dụng JOIN FETCH để load Customer.
     * 
     * @param transaction Transaction cần kiểm tra
     * @throws BusinessRuleException nếu vi phạm quy tắc
     */
    public void validateSavingsAccountRules(Transaction transaction) throws BusinessRuleException {
        Account fromAccount = transaction.getFromAccount();
        Account toAccount = transaction.getToAccount();
        
        if (fromAccount == null || toAccount == null) {
            return; // Đã được validate ở validateAccountStatus
        }
        
        // Kiểm tra nếu tài khoản nguồn là SAVINGS
        if (fromAccount.getAccountType() == Account.AccountType.SAVINGS) {
            // Tài khoản đích phải là TRANSACTION và cùng customer
            if (toAccount.getAccountType() != Account.AccountType.TRANSACTION) {
                throw new BusinessRuleException(
                    "Tài khoản tiết kiệm chỉ có thể chuyển tiền đến tài khoản giao dịch"
                );
            }
            
            // Lưu ý: Customer phải đã được load (sử dụng JOIN FETCH khi query)
            if (!fromAccount.getCustomer().getId().equals(toAccount.getCustomer().getId())) {
                throw new BusinessRuleException(
                    "Tài khoản tiết kiệm chỉ có thể chuyển tiền đến tài khoản giao dịch của cùng khách hàng"
                );
            }
        }
        
        // Kiểm tra nếu tài khoản đích là SAVINGS
        if (toAccount.getAccountType() == Account.AccountType.SAVINGS) {
            // Tài khoản nguồn phải là TRANSACTION và cùng customer
            if (fromAccount.getAccountType() != Account.AccountType.TRANSACTION) {
                throw new BusinessRuleException(
                    "Tài khoản tiết kiệm chỉ có thể nhận tiền từ tài khoản giao dịch"
                );
            }
            
            // Lưu ý: Customer phải đã được load (sử dụng JOIN FETCH khi query)
            if (!fromAccount.getCustomer().getId().equals(toAccount.getCustomer().getId())) {
                throw new BusinessRuleException(
                    "Tài khoản tiết kiệm chỉ có thể nhận tiền từ tài khoản giao dịch của cùng khách hàng"
                );
            }
        }
    }
    
    /**
     * Kiểm tra giới hạn MAX cho tổng giá trị giao dịch trong ngày
     * 
     * Lưu ý: MAX áp dụng cho TỔNG GIÁ TRỊ GIAO DỊCH TRONG NGÀY (bao gồm cả phí), không phải từng giao dịch riêng lẻ.
     * - STANDARD: 100,000,000 VNĐ/ngày
     * - VIP: 500,000,000 VNĐ/ngày
     * 
     * @param transaction Transaction cần kiểm tra
     * @param dailyTransactionTotal Tổng số tiền đã giao dịch trong ngày (từ các transaction SUCCESS, chỉ tính amount)
     * @throws BusinessRuleException nếu vượt quá giới hạn
     */
    public void validateDailyTransactionLimit(Transaction transaction, BigDecimal dailyTransactionTotal) throws BusinessRuleException {
        if (dailyTransactionTotal == null) {
            dailyTransactionTotal = BigDecimal.ZERO;
        }
        
        // Xác định loại khách hàng từ tài khoản nguồn
        Account fromAccount = transaction.getFromAccount();
        if (fromAccount == null || fromAccount.getCustomer() == null) {
            throw new BusinessRuleException("Không thể xác định loại khách hàng");
        }
        
        Customer customer = fromAccount.getCustomer();
        BigDecimal maxLimit = customer.getCustomerType() == Customer.CustomerType.VIP 
            ? MAX_TRANSFER_AMOUNT_VIP 
            : MAX_TRANSFER_AMOUNT_STANDARD;
        
        // Tính tổng giá trị giao dịch bao gồm cả phí (amount + fee)
        BigDecimal transactionValue = transaction.getAmount();
        BigDecimal fee = transaction.getFee() != null ? transaction.getFee() : BigDecimal.ZERO;
        BigDecimal totalTransactionValue = transactionValue.add(fee);
        
        // Tính tổng giá trị giao dịch trong ngày (dailyTotal chỉ tính amount, nên cần tính thêm fee của giao dịch hiện tại)
        BigDecimal newDailyTotal = dailyTransactionTotal.add(totalTransactionValue);
        
        if (newDailyTotal.compareTo(maxLimit) > 0) {
            throw new BusinessRuleException(
                String.format("Vượt quá giới hạn tổng giá trị giao dịch trong ngày (bao gồm phí). " +
                    "Loại KH: %s, Giới hạn: %s, Đã giao dịch: %s, Giao dịch mới (amount): %s, Phí: %s, Tổng giao dịch mới: %s, Tổng sẽ là: %s",
                    customer.getCustomerType(),
                    maxLimit,
                    dailyTransactionTotal,
                    transactionValue,
                    fee,
                    totalTransactionValue,
                    newDailyTotal)
            );
        }
    }
    
    /**
     * Tính phí giao dịch dựa trên loại khách hàng và loại tài khoản
     * 
     * STANDARD:
     * - TRANSACTION: 0.1% số tiền giao dịch
     * - SAVINGS: 0.05% số tiền giao dịch
     * 
     * VIP:
     * - Tất cả: 0.01% số tiền giao dịch
     * 
     * @param transaction Transaction cần tính phí
     * @return Phí giao dịch
     */
    public BigDecimal calculateTransactionFee(Transaction transaction) {
        Account fromAccount = transaction.getFromAccount();
        if (fromAccount == null || fromAccount.getCustomer() == null) {
            log.warn("Cannot calculate fee: account or customer is null");
            return BigDecimal.ZERO;
        }
        
        Customer customer = fromAccount.getCustomer();
        BigDecimal amount = transaction.getAmount();
        
        BigDecimal feeRate;
        
        // VIP: tính phí 0.01% cho tất cả loại tài khoản
        if (customer.getCustomerType() == Customer.CustomerType.VIP) {
            feeRate = FEE_RATE_VIP;
        } else {
            // STANDARD: tính phí theo loại tài khoản
            if (fromAccount.getAccountType() == Account.AccountType.TRANSACTION) {
                feeRate = FEE_RATE_STANDARD_TRANSACTION;
            } else {
                feeRate = FEE_RATE_STANDARD_SAVINGS;
            }
        }
        
        BigDecimal fee = amount.multiply(feeRate);
        // Làm tròn đến 2 chữ số thập phân
        fee = fee.setScale(2, java.math.RoundingMode.HALF_UP);
        
        log.debug("Calculated fee for transaction: amount={}, customerType={}, accountType={}, feeRate={}, fee={}",
            amount, customer.getCustomerType(), fromAccount.getAccountType(), feeRate, fee);
        
        return fee;
    }
    
    /**
     * Custom exception cho business rules
     */
    public static class BusinessRuleException extends Exception {
        public BusinessRuleException(String message) {
            super(message);
        }
    }
}

