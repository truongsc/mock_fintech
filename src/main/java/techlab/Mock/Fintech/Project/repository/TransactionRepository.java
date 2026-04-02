package techlab.Mock.Fintech.Project.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import techlab.Mock.Fintech.Project.model.entity.Transaction;
import techlab.Mock.Fintech.Project.model.enums.TransactionStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, Long> {
    
    Optional<Transaction> findByTransactionCode(String transactionCode);
    
    Optional<Transaction> findByIdempotencyKey(String idempotencyKey);
    
    @Query("SELECT t FROM Transaction t JOIN FETCH t.fromAccount JOIN FETCH t.toAccount WHERE t.id = :id")
    Optional<Transaction> findByIdWithAccounts(@Param("id") Long id);
    
    @Query("SELECT t FROM Transaction t JOIN FETCH t.fromAccount JOIN FETCH t.toAccount WHERE t.transactionCode = :transactionCode")
    Optional<Transaction> findByTransactionCodeWithAccounts(@Param("transactionCode") String transactionCode);
    
    List<Transaction> findByFromAccountId(Long fromAccountId);
    
    List<Transaction> findByToAccountId(Long toAccountId);
    
    List<Transaction> findByStatus(TransactionStatus status);
    
    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM Transaction t " +
           "WHERE t.fromAccount.id = :accountId " +
           "AND DATE(t.createdAt) = :date " +
           "AND t.status = :status")
    BigDecimal sumAmountByFromAccountAndDateAndStatus(
        @Param("accountId") Long accountId,
        @Param("date") LocalDate date,
        @Param("status") TransactionStatus status
    );

    @Query("SELECT COALESCE(SUM(t.amount + COALESCE(t.fee, 0)), 0) FROM Transaction t " +
           "WHERE t.fromAccount.id = :accountId " +
           "AND DATE(t.createdAt) = :date " +
           "AND t.status = :status")
    BigDecimal sumAmountPlusFeeByFromAccountAndDateAndStatus(
        @Param("accountId") Long accountId,
        @Param("date") LocalDate date,
        @Param("status") TransactionStatus status
    );
    
    @Query("SELECT t FROM Transaction t " +
           "WHERE t.fromAccount.id = :accountId " +
           "AND DATE(t.createdAt) = :date " +
           "AND t.status = :status")
    List<Transaction> findByFromAccountAndDateAndStatus(
        @Param("accountId") Long accountId,
        @Param("date") LocalDate date,
        @Param("status") TransactionStatus status
    );

    @Query("SELECT t FROM Transaction t " +
           "JOIN FETCH t.fromAccount fa " +
           "JOIN FETCH t.toAccount ta " +
           "WHERE (fa.accountNumber = :accountNumber OR ta.accountNumber = :accountNumber) " +
           "AND t.createdAt BETWEEN :from AND :to " +
           "ORDER BY t.createdAt DESC")
    List<Transaction> findByAccountNumberAndCreatedAtBetween(
        @Param("accountNumber") String accountNumber,
        @Param("from") LocalDateTime from,
        @Param("to") LocalDateTime to
    );

    @Query("SELECT COUNT(t), COALESCE(SUM(t.amount), 0), COALESCE(SUM(COALESCE(t.fee, 0)), 0) " +
           "FROM Transaction t " +
           "WHERE t.status = :status " +
           "AND t.createdAt BETWEEN :from AND :to")
    Object[] aggregateByStatusAndCreatedAtBetween(
        @Param("status") TransactionStatus status,
        @Param("from") LocalDateTime from,
        @Param("to") LocalDateTime to
    );

    @Query("SELECT COUNT(t), COALESCE(SUM(t.amount), 0), COALESCE(SUM(COALESCE(t.fee, 0)), 0) " +
           "FROM Transaction t " +
           "WHERE DATE(t.createdAt) = :date " +
           "AND t.status = :status")
    Object[] aggregateForBusinessDateAndStatus(
        @Param("date") LocalDate date,
        @Param("status") TransactionStatus status
    );

    @Query("SELECT COUNT(t) FROM Transaction t " +
           "WHERE DATE(t.createdAt) = :date " +
           "AND t.status = :status")
    long countByBusinessDateAndStatus(
        @Param("date") LocalDate date,
        @Param("status") TransactionStatus status
    );

    @Query("SELECT t FROM Transaction t " +
           "WHERE t.status = :status " +
           "AND t.createdAt BETWEEN :from AND :to")
    List<Transaction> findByStatusAndCreatedAtBetween(
        @Param("status") TransactionStatus status,
        @Param("from") LocalDateTime from,
        @Param("to") LocalDateTime to
    );

    @Query("SELECT t FROM Transaction t " +
           "WHERE t.createdAt BETWEEN :from AND :to")
    List<Transaction> findByCreatedAtBetween(
        @Param("from") LocalDateTime from,
        @Param("to") LocalDateTime to
    );
}

