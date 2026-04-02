package techlab.Mock.Fintech.Project.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import techlab.Mock.Fintech.Project.dto.request.TransferRequest;
import techlab.Mock.Fintech.Project.dto.response.EodSummaryResponse;
import techlab.Mock.Fintech.Project.dto.response.FeeReportResponse;
import techlab.Mock.Fintech.Project.dto.response.TransactionResponse;
import techlab.Mock.Fintech.Project.dto.response.TransactionStatementResponse;
import techlab.Mock.Fintech.Project.model.entity.Account;
import techlab.Mock.Fintech.Project.model.entity.Transaction;
import techlab.Mock.Fintech.Project.model.enums.TransactionStatus;
import techlab.Mock.Fintech.Project.model.enums.TransactionType;
import techlab.Mock.Fintech.Project.repository.AccountRepository;
import techlab.Mock.Fintech.Project.repository.TransactionRepository;
import techlab.Mock.Fintech.Project.validation.BusinessRulesValidator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class TransactionService {
    
    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final BusinessRulesValidator businessRulesValidator;
    private final IdempotencyService idempotencyService;
    private final CustomerService customerService;
    private final TransactionTemplate transactionTemplate;
    
    /**
     * Xử lý chuyển tiền nội bộ với @Transactional và rollback khi lỗi
     * 
     * @param request Transfer request
     * @return Transaction response
     */
    @Transactional(rollbackFor = Exception.class)
    public TransactionResponse transfer(TransferRequest request) {
        log.info("Processing transfer request: from {} to {}, amount: {}, idempotencyKey: {}", 
            request.getFromAccountNumber(), request.getToAccountNumber(), 
            request.getAmount(), request.getIdempotencyKey());

        // Tạo sẵn transaction code và lưu accountNumber từ request
        // để nếu lỗi xảy ra ở bước load account (lock timeout, not found, ...) vẫn có đủ dữ liệu log FAILED
        String transactionCode = generateTransactionCode();
        String fromAccountNumber = request.getFromAccountNumber();
        String toAccountNumber = request.getToAccountNumber();

        // Kiểm tra idempotency - nếu đã xử lý trước đó, trả về kết quả cũ
        var existingTransaction = idempotencyService.checkAndGetExistingTransaction(request.getIdempotencyKey());
        if (existingTransaction.isPresent()) {
            log.info("Idempotent request detected, returning existing transaction: {}", 
                existingTransaction.get().getTransactionCode());
            return mapToResponse(existingTransaction.get());
        }

        try {
            // Lấy tài khoản với Customer được load để tính phí đúng
            // KHÔNG dùng FOR UPDATE để tránh lock wait timeout (demo system)
            Account fromAccount = accountRepository.findByAccountNumberWithCustomer(fromAccountNumber)
                .orElseThrow(() -> new RuntimeException("From account not found: " + fromAccountNumber));
            
            Account toAccount = accountRepository.findByAccountNumberWithCustomer(toAccountNumber)
                .orElseThrow(() -> new RuntimeException("To account not found: " + toAccountNumber));

            // Tính tổng giá trị đã giao dịch trong ngày (chỉ tính SUCCESS, bao gồm amount + fee)
            BigDecimal dailyTotal = transactionRepository.sumAmountPlusFeeByFromAccountAndDateAndStatus(
                fromAccount.getId(),
                LocalDate.now(),
                TransactionStatus.SUCCESS
            );
            
            // Tính phí giao dịch (cần Customer được load)
            BigDecimal transactionFee = BigDecimal.ZERO;
            Transaction tempTransactionForFee = Transaction.builder()
                .fromAccount(fromAccount)
                .toAccount(toAccount)
                .amount(request.getAmount())
                .build();
            transactionFee = businessRulesValidator.calculateTransactionFee(tempTransactionForFee);
            log.info("Calculated transaction fee: {} for amount: {}, customerType: {}, accountType: {}", 
                transactionFee, request.getAmount(), 
                fromAccount.getCustomer() != null ? fromAccount.getCustomer().getCustomerType() : "null",
                fromAccount.getAccountType());
            
            // Tổng số tiền cần trừ từ tài khoản nguồn (amount + fee)
            BigDecimal totalDeduction = request.getAmount().add(transactionFee);
            
            // Kiểm tra số dư đủ để trả cả phí
            if (!fromAccount.hasSufficientBalance(totalDeduction)) {
                throw new RuntimeException(
                    String.format("Số dư không đủ để thực hiện giao dịch và trả phí. " +
                        "Số dư hiện tại: %s, Số tiền cần: %s, Phí: %s, Tổng: %s",
                        fromAccount.getBalance(), request.getAmount(), transactionFee, totalDeduction)
                );
            }
            
            // Tạo transaction tạm để validate business rules
            Transaction tempTransaction = Transaction.builder()
                .transactionCode(transactionCode)
                .fromAccount(fromAccount)
                .toAccount(toAccount)
                .amount(request.getAmount())
                .fee(transactionFee)
                .type(TransactionType.TRANSFER)
                .status(TransactionStatus.PENDING)
                .description(request.getDescription())
                .idempotencyKey(request.getIdempotencyKey())
                .build();
            
            // Validate business rules TRƯỚC KHI tạo transaction trong DB
            businessRulesValidator.validateTransaction(tempTransaction, dailyTotal);
            
            // Cập nhật số dư (trừ cả phí từ tài khoản nguồn)
            fromAccount.setBalance(fromAccount.getBalance().subtract(totalDeduction));
            toAccount.setBalance(toAccount.getBalance().add(request.getAmount()));
            
            accountRepository.save(fromAccount);
            accountRepository.save(toAccount);
            log.info("Account balances updated: fromAccount={}, toAccount={}", 
                fromAccount.getAccountNumber(), toAccount.getAccountNumber());
            
            // Tạo transaction SUCCESS trực tiếp trong transaction riêng (đã validate rồi)
            Transaction successTransaction = createSuccessTransaction(
                transactionCode, fromAccount, toAccount, request.getAmount(), 
                transactionFee, request.getDescription(), request.getIdempotencyKey()
            );
            log.info("Transaction created with SUCCESS status: code={}, id={}, fee={}", 
                transactionCode, successTransaction.getId(), transactionFee);
            
            // Lưu idempotency key
            idempotencyService.saveIdempotencyKey(request.getIdempotencyKey(), successTransaction.getId());
            
            // Tự động cập nhật customer_type cho cả 2 khách hàng sau khi giao dịch thành công
            try {
                customerService.updateCustomerType(fromAccount.getCustomer().getId());
                if (!fromAccount.getCustomer().getId().equals(toAccount.getCustomer().getId())) {
                    customerService.updateCustomerType(toAccount.getCustomer().getId());
                }
            } catch (Exception e) {
                log.warn("Failed to update customer type after transaction: {}", e.getMessage());
            }
            
            log.info("Transfer completed successfully: {}", transactionCode);
            return mapToResponse(successTransaction);
            
        } catch (BusinessRulesValidator.BusinessRuleException e) {
            // Business rule violation - rollback transaction nhưng vẫn lưu transaction FAILED
            log.error("Business rule violation: {}", e.getMessage());
            log.error("=== CAUGHT BusinessRuleException - About to save failed transaction ===");
            log.error("Transaction Code: {}, From: {}, To: {}, Amount: {}", 
                transactionCode, fromAccountNumber, toAccountNumber, request.getAmount());
            
            // Đảm bảo các biến không null
            if (transactionCode == null || fromAccountNumber == null || toAccountNumber == null) {
                log.error("CRITICAL: Required variables are null! transactionCode: {}, fromAccountNumber: {}, toAccountNumber: {}", 
                    transactionCode, fromAccountNumber, toAccountNumber);
            }
            
            // Tính phí để lưu vào failed transaction (cần Customer được load)
            BigDecimal transactionFee = BigDecimal.ZERO;
            try {
                Account fromAccountForFee = accountRepository.findByAccountNumberWithCustomer(fromAccountNumber).orElse(null);
                Account toAccountForFee = accountRepository.findByAccountNumberWithCustomer(toAccountNumber).orElse(null);
                if (fromAccountForFee != null && toAccountForFee != null) {
                    Transaction tempForFee = Transaction.builder()
                        .fromAccount(fromAccountForFee)
                        .toAccount(toAccountForFee)
                        .amount(request.getAmount())
                        .build();
                    transactionFee = businessRulesValidator.calculateTransactionFee(tempForFee);
                    log.info("Calculated fee for failed transaction: {}", transactionFee);
                }
            } catch (Exception feeException) {
                log.warn("Could not calculate fee for failed transaction: {}", feeException.getMessage());
            }
            
            try {
                log.error("Calling saveFailedTransactionByCode NOW...");
                saveFailedTransactionByCode(transactionCode, fromAccountNumber, toAccountNumber, 
                    request.getAmount(), transactionFee, request.getDescription(), request.getIdempotencyKey(), e.getMessage());
                log.error("=== SUCCESS: saveFailedTransactionByCode completed for: {} ===", transactionCode);
            } catch (Exception saveException) {
                // Log lỗi khi lưu failed transaction nhưng không throw để transaction chính vẫn rollback
                log.error("CRITICAL: Exception in saveFailedTransactionByCode: {} - Error Type: {}, Message: {}", 
                    transactionCode, saveException.getClass().getName(), saveException.getMessage(), saveException);
                log.error("CRITICAL: Stack trace:", saveException);
            }
            
            // Transaction sẽ tự động rollback do @Transactional(rollbackFor = Exception.class)
            throw new RuntimeException("Transfer failed: " + e.getMessage(), e);
            
        } catch (Exception e) {
            // Lỗi khác - rollback transaction nhưng vẫn lưu transaction FAILED
            log.error("Error processing transfer: {}", e.getMessage(), e);
            
            // Tính phí để lưu vào failed transaction (cần Customer được load)
            BigDecimal transactionFee = BigDecimal.ZERO;
            try {
                Account fromAccountForFee = accountRepository.findByAccountNumberWithCustomer(fromAccountNumber).orElse(null);
                Account toAccountForFee = accountRepository.findByAccountNumberWithCustomer(toAccountNumber).orElse(null);
                if (fromAccountForFee != null && toAccountForFee != null) {
                    Transaction tempForFee = Transaction.builder()
                        .fromAccount(fromAccountForFee)
                        .toAccount(toAccountForFee)
                        .amount(request.getAmount())
                        .build();
                    transactionFee = businessRulesValidator.calculateTransactionFee(tempForFee);
                    log.info("Calculated fee for failed transaction: {}", transactionFee);
                }
            } catch (Exception feeException) {
                log.warn("Could not calculate fee for failed transaction: {}", feeException.getMessage());
            }
            
            try {
                saveFailedTransactionByCode(transactionCode, fromAccountNumber, toAccountNumber, 
                    request.getAmount(), transactionFee, request.getDescription(), request.getIdempotencyKey(), 
                    "Internal error: " + e.getMessage());
            } catch (Exception saveException) {
                // Log lỗi khi lưu failed transaction nhưng không throw để transaction chính vẫn rollback
                log.error("CRITICAL: Failed to save failed transaction: {} - {}", transactionCode, saveException.getMessage(), saveException);
            }
            
            // Transaction sẽ tự động rollback
            throw new RuntimeException("Transfer failed: " + e.getMessage(), e);
        }
    }
    
    @Transactional(readOnly = true)
    public TransactionResponse getTransactionById(Long id) {
        log.debug("Getting transaction by id: {}", id);
        Transaction transaction = transactionRepository.findByIdWithAccounts(id)
            .orElseThrow(() -> new RuntimeException("Transaction not found with id: " + id));
        return mapToResponse(transaction);
    }
    
    @Transactional(readOnly = true)
    public java.util.List<TransactionResponse> getTransactionsByAccount(String accountNumber) {
        log.debug("Getting transactions by account number: {}", accountNumber);
        Account account = accountRepository.findByAccountNumberWithCustomer(accountNumber)
            .orElseThrow(() -> new RuntimeException("Account not found with account number: " + accountNumber));
        
        var outgoing = transactionRepository.findByFromAccountId(account.getId()).stream()
            .map(this::mapToResponse)
            .toList();
        var incoming = transactionRepository.findByToAccountId(account.getId()).stream()
            .map(this::mapToResponse)
            .toList();
        
        // Gộp và sắp xếp theo createdAt giảm dần
        return java.util.stream.Stream.concat(outgoing.stream(), incoming.stream())
            .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
            .toList();
    }

    @Transactional(readOnly = true)
    public TransactionStatementResponse getStatementByAccountAndPeriod(
        String accountNumber,
        LocalDateTime from,
        LocalDateTime to
    ) {
        log.debug("Getting statement for account {} from {} to {}", accountNumber, from, to);

        List<Transaction> transactions = transactionRepository
            .findByAccountNumberAndCreatedAtBetween(accountNumber, from, to);

        List<TransactionResponse> transactionResponses = transactions.stream()
            .map(this::mapToResponse)
            .toList();

        java.math.BigDecimal totalOutgoing = java.math.BigDecimal.ZERO;
        java.math.BigDecimal totalIncoming = java.math.BigDecimal.ZERO;
        java.math.BigDecimal totalFee = java.math.BigDecimal.ZERO;

        for (Transaction t : transactions) {
            boolean isOutgoing = t.getFromAccount() != null
                && accountNumber.equals(t.getFromAccount().getAccountNumber());

            if (isOutgoing) {
                totalOutgoing = totalOutgoing.add(t.getAmount());
                if (t.getFee() != null) {
                    totalFee = totalFee.add(t.getFee());
                }
            } else if (t.getToAccount() != null
                && accountNumber.equals(t.getToAccount().getAccountNumber())) {
                totalIncoming = totalIncoming.add(t.getAmount());
            }
        }

        return TransactionStatementResponse.builder()
            .accountNumber(accountNumber)
            .fromDate(from)
            .toDate(to)
            .transactions(transactionResponses)
            .totalOutgoingAmount(totalOutgoing)
            .totalIncomingAmount(totalIncoming)
            .totalFee(totalFee)
            .build();
    }

    @Transactional(readOnly = true)
    public FeeReportResponse getFeeReport(LocalDate from, LocalDate to) {
        log.debug("Getting fee report from {} to {}", from, to);

        LocalDateTime fromDateTime = from.atStartOfDay();
        LocalDateTime toDateTime = to.plusDays(1).atStartOfDay().minusNanos(1);

        long totalTransactions = 0L;
        java.math.BigDecimal totalAmount = java.math.BigDecimal.ZERO;
        java.math.BigDecimal totalFee = java.math.BigDecimal.ZERO;

        // Lấy tất cả giao dịch SUCCESS trong khoảng và tính toán bằng Java
        List<Transaction> successTx = transactionRepository
            .findByStatusAndCreatedAtBetween(TransactionStatus.SUCCESS, fromDateTime, toDateTime);

        totalTransactions = successTx.size();
        for (Transaction t : successTx) {
            if (t.getAmount() != null) {
                totalAmount = totalAmount.add(t.getAmount());
            }
            if (t.getFee() != null) {
                totalFee = totalFee.add(t.getFee());
            }
        }

        return FeeReportResponse.builder()
            .fromDate(from)
            .toDate(to)
            .totalTransactions(totalTransactions)
            .totalAmount(totalAmount)
            .totalFee(totalFee)
            .build();
    }

    @Transactional(readOnly = true)
    public EodSummaryResponse getEodSummary(LocalDate businessDate) {
        log.debug("Getting EOD summary for date {}", businessDate);

        LocalDateTime fromDateTime = businessDate.atStartOfDay();
        LocalDateTime toDateTime = businessDate.plusDays(1).atStartOfDay().minusNanos(1);

        // Lấy toàn bộ giao dịch trong ngày
        List<Transaction> allTx = transactionRepository
            .findByCreatedAtBetween(fromDateTime, toDateTime);
        List<Transaction> successTx = allTx.stream()
            .filter(t -> t.getStatus() == TransactionStatus.SUCCESS)
            .toList();
        List<Transaction> failedTx = allTx.stream()
            .filter(t -> t.getStatus() == TransactionStatus.FAILED)
            .toList();

        long totalTransactions = 0L;
        java.math.BigDecimal totalAmount = java.math.BigDecimal.ZERO;
        java.math.BigDecimal totalFee = java.math.BigDecimal.ZERO;

        totalTransactions = allTx.size();
        for (Transaction t : successTx) {
            if (t.getAmount() != null) {
                totalAmount = totalAmount.add(t.getAmount());
            }
            if (t.getFee() != null) {
                totalFee = totalFee.add(t.getFee());
            }
        }

        long successTransactions = successTx.size();
        long failedTransactions = failedTx.size();

        return EodSummaryResponse.builder()
            .businessDate(businessDate)
            .totalTransactions(totalTransactions)
            .successTransactions(successTransactions)
            .failedTransactions(failedTransactions)
            .totalAmount(totalAmount)
            .totalFee(totalFee)
            .build();
    }
    
    @Transactional(readOnly = true)
    public TransactionResponse getTransactionByCode(String transactionCode) {
        log.debug("Getting transaction by code: {}", transactionCode);
        Transaction transaction = transactionRepository.findByTransactionCodeWithAccounts(transactionCode)
            .orElseThrow(() -> new RuntimeException("Transaction not found with code: " + transactionCode));
        return mapToResponse(transaction);
    }

    @Transactional(readOnly = true)
    public java.util.List<TransactionResponse> getAllTransactions() {
        log.debug("Getting all transactions");
        return transactionRepository.findAll().stream()
            .map(this::mapToResponse)
            .toList();
    }
    
    /**
     * Lấy tất cả giao dịch FAILED từ bảng transactions
     */
    @Transactional(readOnly = true)
    public java.util.List<TransactionResponse> getAllFailedTransactions() {
        log.debug("Getting all failed transactions from transactions table");
        return transactionRepository.findByStatus(TransactionStatus.FAILED).stream()
            .map(this::mapToResponse)
            .toList();
    }
    
    /**
     * Lấy tất cả giao dịch (SUCCESS + PENDING + FAILED) từ bảng transactions
     */
    @Transactional(readOnly = true)
    public java.util.List<TransactionResponse> getAllTransactionsIncludingFailed() {
        log.debug("Getting all transactions including failed from transactions table");
        return transactionRepository.findAll().stream()
            .map(this::mapToResponse)
            .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
            .toList();
    }
    
    /**
     * Tạo transaction với status PENDING trong transaction riêng
     * Đảm bảo transaction được lưu ngay cả khi transaction chính rollback
     * Reload Account entities để đảm bảo chúng được attach vào persistence context của transaction riêng
     * Sử dụng TransactionTemplate để tránh vấn đề self-invocation với @Transactional
     */
    public Transaction createPendingTransaction(
            String transactionCode, Account fromAccount, Account toAccount, 
            BigDecimal amount, BigDecimal fee, String description, String idempotencyKey) {
        
        log.info("Creating pending transaction: code={}, amount={}, fee={}", transactionCode, amount, fee);
        
        return transactionTemplate.execute(status -> {
            // Reload Account entities trong transaction riêng để tránh detached entity
            Account persistedFromAccount = accountRepository.findByAccountNumber(fromAccount.getAccountNumber())
                .orElseThrow(() -> new RuntimeException("From account not found: " + fromAccount.getAccountNumber()));
            Account persistedToAccount = accountRepository.findByAccountNumber(toAccount.getAccountNumber())
                .orElseThrow(() -> new RuntimeException("To account not found: " + toAccount.getAccountNumber()));
            
            BigDecimal finalFee = fee != null ? fee : BigDecimal.ZERO;
            log.info("Saving transaction with fee: {}", finalFee);
            
            Transaction transaction = Transaction.builder()
                .transactionCode(transactionCode)
                .fromAccount(persistedFromAccount)
                .toAccount(persistedToAccount)
                .amount(amount)
                .fee(finalFee)
                .type(TransactionType.TRANSFER)
                .status(TransactionStatus.PENDING)
                .description(description)
                .idempotencyKey(idempotencyKey)
                .processedAt(LocalDateTime.now())
                .build();
            
            Transaction savedTransaction = transactionRepository.save(transaction);
            transactionRepository.flush();
            log.info("Pending transaction saved: code={}, id={}, fee={}", 
                transactionCode, savedTransaction.getId(), savedTransaction.getFee());
            return savedTransaction;
        });
    }
    
    /**
     * Tạo transaction với status SUCCESS trong transaction riêng
     * Đảm bảo transaction được lưu ngay cả khi transaction chính rollback
     * Sử dụng TransactionTemplate để tránh vấn đề self-invocation với @Transactional
     */
    public Transaction createSuccessTransaction(
            String transactionCode, Account fromAccount, Account toAccount, 
            BigDecimal amount, BigDecimal fee, String description, String idempotencyKey) {
        
        log.info("Creating success transaction: code={}, amount={}, fee={}", transactionCode, amount, fee);
        
        return transactionTemplate.execute(status -> {
            // Reload Account entities trong transaction riêng để tránh detached entity
            Account persistedFromAccount = accountRepository.findByAccountNumber(fromAccount.getAccountNumber())
                .orElseThrow(() -> new RuntimeException("From account not found: " + fromAccount.getAccountNumber()));
            Account persistedToAccount = accountRepository.findByAccountNumber(toAccount.getAccountNumber())
                .orElseThrow(() -> new RuntimeException("To account not found: " + toAccount.getAccountNumber()));
            
            BigDecimal finalFee = fee != null ? fee : BigDecimal.ZERO;
            
            Transaction transaction = Transaction.builder()
                .transactionCode(transactionCode)
                .fromAccount(persistedFromAccount)
                .toAccount(persistedToAccount)
                .amount(amount)
                .fee(finalFee)
                .type(TransactionType.TRANSFER)
                .status(TransactionStatus.SUCCESS)
                .description(description)
                .idempotencyKey(idempotencyKey)
                .processedAt(LocalDateTime.now())
                .build();
            
            Transaction savedTransaction = transactionRepository.save(transaction);
            transactionRepository.flush();
            log.info("Success transaction saved: code={}, id={}, fee={}", 
                transactionCode, savedTransaction.getId(), savedTransaction.getFee());
            return savedTransaction;
        });
    }
    
    /**
     * Lưu transaction với status FAILED trong một transaction riêng
     * Sử dụng REQUIRES_NEW để đảm bảo transaction FAILED được lưu ngay cả khi transaction chính rollback
     * 
     * @param transaction Transaction cần lưu với status FAILED
     * @param failureReason Lý do lỗi
     * @deprecated Sử dụng saveFailedTransactionByCode thay thế
     */
    @Deprecated
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveFailedTransaction(Transaction transaction, String failureReason) {
        saveFailedTransactionByCode(
            transaction.getTransactionCode(),
            transaction.getFromAccount().getAccountNumber(),
            transaction.getToAccount().getAccountNumber(),
            transaction.getAmount(),
            transaction.getFee() != null ? transaction.getFee() : BigDecimal.ZERO,
            transaction.getDescription(),
            transaction.getIdempotencyKey(),
            failureReason
        );
    }
    
    /**
     * Lưu transaction với status FAILED trong một transaction riêng
     * Sử dụng REQUIRES_NEW để đảm bảo transaction FAILED được lưu ngay cả khi transaction chính rollback
     * 
     * @param transactionCode Transaction code
     * @param fromAccountNumber Số tài khoản nguồn
     * @param toAccountNumber Số tài khoản đích
     * @param amount Số tiền
     * @param description Mô tả
     * @param idempotencyKey Idempotency key
     * @param failureReason Lý do lỗi
     */
    /**
     * Lưu transaction với status FAILED vào bảng transactions trong transaction riêng độc lập
     * Sử dụng TransactionTemplate với REQUIRES_NEW để đảm bảo transaction được commit ngay cả khi transaction chính rollback
     * TransactionTemplate được sử dụng để tránh vấn đề self-invocation với @Transactional
     */
    public void saveFailedTransactionByCode(
            String transactionCode, String fromAccountNumber, String toAccountNumber,
            BigDecimal amount, BigDecimal fee, String description, String idempotencyKey, String failureReason) {
        
        log.error("=== START saveFailedTransactionByCode ===");
        log.error("Saving failed transaction: {} with reason: {}", transactionCode, failureReason);
        log.error("Transaction details - fromAccount: {}, toAccount: {}, amount: {}", 
            fromAccountNumber, toAccountNumber, amount);
        
        try {
            // Sử dụng TransactionTemplate để đảm bảo transaction độc lập (REQUIRES_NEW)
            // Tránh vấn đề self-invocation với @Transactional
            transactionTemplate.executeWithoutResult(status -> {
                // Reload Account entities trong transaction mới để tránh detached entity
                Account fromAccount = accountRepository.findByAccountNumber(fromAccountNumber)
                        .orElse(null);
                Account toAccount = accountRepository.findByAccountNumber(toAccountNumber)
                        .orElse(null);

                if (fromAccount == null || toAccount == null) {
                    log.error("Audit FAILED: Account not found - fromAccount: {}, toAccount: {}", 
                            fromAccount != null ? "found" : "null",
                            toAccount != null ? "found" : "null");
                    // Không throw exception, chỉ return để transaction vẫn commit (nếu có dữ liệu khác)
                    return;
                }

                // Kiểm tra xem đã có transaction với code này chưa
                Transaction existing = transactionRepository.findByTransactionCode(transactionCode)
                        .orElse(null);

                Transaction toSave;
                if (existing != null) {
                    log.error("Found existing transaction {}, updating to FAILED", transactionCode);
                    existing.setStatus(TransactionStatus.FAILED);
                    existing.setFailureReason(failureReason);
                    if (description != null) {
                        existing.setDescription(description);
                    }
                    if (fee != null) {
                        existing.setFee(fee);
                    }
                    existing.setProcessedAt(LocalDateTime.now());
                    toSave = existing;
                } else {
                    log.error("Creating new FAILED transaction {}", transactionCode);
                    toSave = Transaction.builder()
                            .transactionCode(transactionCode)
                            .fromAccount(fromAccount)
                            .toAccount(toAccount)
                            .amount(amount)
                            .fee(fee != null ? fee : BigDecimal.ZERO)
                            .type(TransactionType.TRANSFER)
                            .status(TransactionStatus.FAILED)
                            .description(description)
                            .failureReason(failureReason)
                            .idempotencyKey(idempotencyKey)
                            .processedAt(LocalDateTime.now())
                            .build();
                }

                Transaction saved = transactionRepository.save(toSave);
                transactionRepository.flush();

                log.error("=== SUCCESS: Failed transaction saved - id={}, code={}, status={} ===",
                        saved.getId(), saved.getTransactionCode(), saved.getStatus());
            });
        } catch (Exception e) {
            // Catch exception từ executeWithoutResult để không ảnh hưởng đến transaction chính
            // TransactionTemplate sẽ tự động rollback nếu có exception, nhưng chúng ta đã catch ở đây
            log.error("CRITICAL: Failed to save failed transaction {} - {}: {}",
                    transactionCode, e.getClass().getName(), e.getMessage(), e);
            log.error("CRITICAL: Stack trace:", e);
        }

        log.error("=== END saveFailedTransactionByCode ===");
    }
    
    /**
     * Cập nhật status của transaction trong transaction riêng
     * Đảm bảo được lưu ngay cả khi transaction chính rollback
     * Sử dụng TransactionTemplate để tránh vấn đề self-invocation với @Transactional
     * 
     * @return Transaction đã được cập nhật
     */
    /**
     * Cập nhật status của transaction trong transaction riêng
     * Đảm bảo được lưu ngay cả khi transaction chính rollback
     * Sử dụng TransactionTemplate để tránh vấn đề self-invocation với @Transactional
     * 
     * @return Transaction đã được cập nhật
     */
    public Transaction updateTransactionStatus(String transactionCode, TransactionStatus status, String failureReason) {
        log.info("Updating transaction status: code={}, status={}", transactionCode, status);
        
        return transactionTemplate.execute(txStatus -> {
            Transaction transaction = transactionRepository.findByTransactionCode(transactionCode)
                .orElseThrow(() -> new RuntimeException("Transaction not found: " + transactionCode));
            
            transaction.setStatus(status);
            transaction.setProcessedAt(LocalDateTime.now());
            if (failureReason != null) {
                transaction.setFailureReason(failureReason);
            }
            Transaction saved = transactionRepository.save(transaction);
            transactionRepository.flush();
            log.info("Transaction status updated: code={}, id={}, status={}", 
                transactionCode, saved.getId(), saved.getStatus());
            return saved;
        });
    }
    
    /**
     * Generate unique transaction code
     */
    private String generateTransactionCode() {
        return "TXN" + System.currentTimeMillis() + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
    
    private TransactionResponse mapToResponse(Transaction transaction) {
        return TransactionResponse.builder()
            .id(transaction.getId())
            .transactionCode(transaction.getTransactionCode())
            .fromAccountNumber(transaction.getFromAccount().getAccountNumber())
            .toAccountNumber(transaction.getToAccount().getAccountNumber())
            .amount(transaction.getAmount())
            .fee(transaction.getFee() != null ? transaction.getFee() : BigDecimal.ZERO)
            .type(transaction.getType().name())
            .status(transaction.getStatus().name())
            .description(transaction.getDescription())
            .failureReason(transaction.getFailureReason())
            .createdAt(transaction.getCreatedAt())
            .processedAt(transaction.getProcessedAt())
            .build();
    }
}

