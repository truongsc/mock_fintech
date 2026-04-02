package techlab.Mock.Fintech.Project.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import techlab.Mock.Fintech.Project.dto.request.CreateAccountRequest;
import techlab.Mock.Fintech.Project.dto.response.AccountResponse;
import techlab.Mock.Fintech.Project.model.entity.Account;
import techlab.Mock.Fintech.Project.model.entity.Customer;
import techlab.Mock.Fintech.Project.repository.AccountRepository;
import techlab.Mock.Fintech.Project.repository.CustomerRepository;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AccountService {
    
    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    
    @Transactional(readOnly = true)
    public List<AccountResponse> getAllAccounts() {
        log.debug("Getting all accounts");
        return accountRepository.findAll().stream()
            .map(this::mapToResponse)
            .collect(Collectors.toList());
    }
    
    @Transactional(readOnly = true)
    public AccountResponse getAccountById(Long id) {
        log.debug("Getting account by id: {}", id);
        Account account = accountRepository.findByIdWithCustomer(id)
            .orElseThrow(() -> new RuntimeException("Account not found with id: " + id));
        return mapToResponse(account);
    }
    
    @Transactional(readOnly = true)
    public AccountResponse getAccountByAccountNumber(String accountNumber) {
        log.debug("Getting account by account number: {}", accountNumber);
        Account account = accountRepository.findByAccountNumberWithCustomer(accountNumber)
            .orElseThrow(() -> new RuntimeException("Account not found with account number: " + accountNumber));
        return mapToResponse(account);
    }
    
    @Transactional(readOnly = true)
    public List<AccountResponse> getAccountsByCustomerId(Long customerId) {
        log.debug("Getting accounts by customer id: {}", customerId);
        return accountRepository.findByCustomerId(customerId).stream()
            .map(this::mapToResponse)
            .collect(Collectors.toList());
    }
    
    @Transactional
    public AccountResponse createAccount(CreateAccountRequest request) {
        log.info("Creating account: {} for customer: {}", request.getAccountNumber(), request.getCustomerId());
        
        // Kiểm tra customer tồn tại
        Customer customer = customerRepository.findById(request.getCustomerId())
            .orElseThrow(() -> new RuntimeException("Customer not found with id: " + request.getCustomerId()));
        
        // Kiểm tra account number đã tồn tại
        if (accountRepository.existsByAccountNumber(request.getAccountNumber())) {
            throw new RuntimeException("Account number already exists: " + request.getAccountNumber());
        }
        
        Account.AccountType accountType = Account.AccountType.TRANSACTION;
        if (request.getAccountType() != null) {
            try {
                accountType = Account.AccountType.valueOf(request.getAccountType());
            } catch (IllegalArgumentException e) {
                throw new RuntimeException("Invalid account type: " + request.getAccountType());
            }
        }
        
        Account.AccountStatus status = Account.AccountStatus.ACTIVE;
        if (request.getStatus() != null) {
            try {
                status = Account.AccountStatus.valueOf(request.getStatus());
            } catch (IllegalArgumentException e) {
                throw new RuntimeException("Invalid status: " + request.getStatus());
            }
        }
        
        Account account = Account.builder()
            .accountNumber(request.getAccountNumber())
            .customer(customer)
            .balance(java.math.BigDecimal.ZERO)
            .status(status)
            .accountType(accountType)
            .build();
        
        account = accountRepository.save(account);
        log.info("Account created successfully: {}", account.getId());
        return mapToResponse(account);
    }
    
    @Transactional
    public void deleteAccount(Long id) {
        log.info("Deleting account: {}", id);
        
        if (!accountRepository.existsById(id)) {
            throw new RuntimeException("Account not found with id: " + id);
        }
        
        accountRepository.deleteById(id);
        log.info("Account deleted successfully: {}", id);
    }
    
    private AccountResponse mapToResponse(Account account) {
        return AccountResponse.builder()
            .id(account.getId())
            .accountNumber(account.getAccountNumber())
            .customerId(account.getCustomer().getId())
            .customerName(account.getCustomer().getFullName())
            .balance(account.getBalance())
            .status(account.getStatus().name())
            .accountType(account.getAccountType().name())
            .createdAt(account.getCreatedAt())
            .updatedAt(account.getUpdatedAt())
            .build();
    }
}

