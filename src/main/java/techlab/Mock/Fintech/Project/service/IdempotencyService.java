package techlab.Mock.Fintech.Project.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import techlab.Mock.Fintech.Project.model.entity.IdempotencyKey;
import techlab.Mock.Fintech.Project.model.entity.Transaction;
import techlab.Mock.Fintech.Project.repository.IdempotencyKeyRepository;
import techlab.Mock.Fintech.Project.repository.TransactionRepository;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class IdempotencyService {
    
    private final IdempotencyKeyRepository idempotencyKeyRepository;
    private final TransactionRepository transactionRepository;
    
    /**
     * Kiểm tra và lưu idempotency key
     * Nếu key đã tồn tại, trả về transaction đã xử lý trước đó
     * 
     * @param keyValue Idempotency key
     * @return Transaction đã xử lý trước đó (nếu có), null nếu chưa có
     */
    @Transactional(readOnly = true)
    public Optional<Transaction> checkAndGetExistingTransaction(String keyValue) {
        log.debug("Checking idempotency key: {}", keyValue);
        
        Optional<IdempotencyKey> existingKey = idempotencyKeyRepository.findByKeyValue(keyValue);
        
        if (existingKey.isPresent()) {
            IdempotencyKey idempotencyKey = existingKey.get();
            
            // Kiểm tra key có hết hạn không
            if (idempotencyKey.getExpiresAt().isBefore(LocalDateTime.now())) {
                log.warn("Idempotency key expired: {}", keyValue);
                return Optional.empty();
            }
            
            // Trả về transaction đã xử lý trước đó
            Optional<Transaction> existingTransaction = 
                transactionRepository.findById(idempotencyKey.getTransactionId());
            
            if (existingTransaction.isPresent()) {
                log.info("Found existing transaction for idempotency key: {}, transaction: {}", 
                    keyValue, existingTransaction.get().getTransactionCode());
                return existingTransaction;
            }
        }
        
        return Optional.empty();
    }
    
    /**
     * Lưu idempotency key sau khi transaction được tạo thành công
     * 
     * @param keyValue Idempotency key
     * @param transactionId Transaction ID
     */
    @Transactional
    public void saveIdempotencyKey(String keyValue, Long transactionId) {
        log.debug("Saving idempotency key: {} for transaction: {}", keyValue, transactionId);
        
        IdempotencyKey idempotencyKey = IdempotencyKey.builder()
            .keyValue(keyValue)
            .transactionId(transactionId)
            .expiresAt(LocalDateTime.now().plusHours(24))
            .build();
        
        idempotencyKeyRepository.save(idempotencyKey);
        log.info("Idempotency key saved: {} for transaction: {}", keyValue, transactionId);
    }
    
    /**
     * Xóa các idempotency key đã hết hạn
     */
    @Transactional
    public void cleanupExpiredKeys() {
        log.debug("Cleaning up expired idempotency keys");
        idempotencyKeyRepository.deleteExpiredKeys(LocalDateTime.now());
        log.info("Expired idempotency keys cleaned up");
    }
}

