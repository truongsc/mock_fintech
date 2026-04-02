package techlab.Mock.Fintech.Project.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import techlab.Mock.Fintech.Project.dto.request.CreateCustomerRequest;
import techlab.Mock.Fintech.Project.dto.request.UpdateCustomerRequest;
import techlab.Mock.Fintech.Project.dto.response.CustomerResponse;
import techlab.Mock.Fintech.Project.model.entity.Account;
import techlab.Mock.Fintech.Project.model.entity.Customer;
import techlab.Mock.Fintech.Project.repository.AccountRepository;
import techlab.Mock.Fintech.Project.repository.CustomerRepository;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CustomerService {
    
    private final CustomerRepository customerRepository;
    private final AccountRepository accountRepository;
    
    @Transactional(readOnly = true)
    public List<CustomerResponse> getAllCustomers() {
        log.debug("Getting all customers");
        return customerRepository.findAll().stream()
            .map(this::mapToResponse)
            .collect(Collectors.toList());
    }
    
    /**
     * Lấy danh sách khách hàng có thể tạo tài khoản:
     * - Khách hàng chưa có tài khoản nào
     * - Khách hàng chỉ có 1 loại tài khoản (có thể tạo loại còn lại)
     */
    @Transactional(readOnly = true)
    public List<CustomerResponse> getCustomersAvailableForAccountCreation() {
        log.debug("Getting customers available for account creation");
        List<Customer> allCustomers = customerRepository.findAll();
        
        return allCustomers.stream()
            .map(customer -> {
                // Lấy danh sách tài khoản của khách hàng
                List<Account> accounts = accountRepository.findByCustomerId(customer.getId());
                    
                // Xác định loại tài khoản đã có
                Set<Account.AccountType> accountTypes = accounts.stream()
                    .map(Account::getAccountType)
                    .collect(Collectors.toSet());
                
                boolean hasTransaction = accountTypes.contains(Account.AccountType.TRANSACTION);
                boolean hasSavings = accountTypes.contains(Account.AccountType.SAVINGS);
                
                // Chỉ trả về nếu chưa có tài khoản hoặc thiếu 1 trong 2 loại
                if (accounts.isEmpty() || !(hasTransaction && hasSavings)) {
                    CustomerResponse response = mapToResponse(customer);
                    response.setHasTransaction(hasTransaction);
                    response.setHasSavings(hasSavings);
                    return response;
                }
                
                return null;
            })
            .filter(response -> response != null)
            .collect(Collectors.toList());
    }
    
    @Transactional(readOnly = true)
    public CustomerResponse getCustomerById(Long id) {
        log.debug("Getting customer by id: {}", id);
        Customer customer = customerRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("Customer not found with id: " + id));
        return mapToResponse(customer);
    }
    
    @Transactional
    public CustomerResponse createCustomer(CreateCustomerRequest request) {
        log.info("Creating customer: {}", request.getEmail());
        
        // Kiểm tra email đã tồn tại
        if (customerRepository.existsByEmail(request.getEmail())) {
            throw new RuntimeException("Email already exists: " + request.getEmail());
        }
        
        // Kiểm tra phone number đã tồn tại
        if (customerRepository.existsByPhoneNumber(request.getPhoneNumber())) {
            throw new RuntimeException("Phone number already exists: " + request.getPhoneNumber());
        }
        
        // Kiểm tra identity number đã tồn tại
        if (customerRepository.existsByIdentityNumber(request.getIdentityNumber())) {
            throw new RuntimeException("Identity number already exists: " + request.getIdentityNumber());
        }
        
        Customer customer = Customer.builder()
            .fullName(request.getFullName())
            .email(request.getEmail())
            .phoneNumber(request.getPhoneNumber())
            .address(request.getAddress())
            .identityNumber(request.getIdentityNumber())
            .status(Customer.CustomerStatus.ACTIVE)
            .build();
        
        customer = customerRepository.save(customer);
        log.info("Customer created successfully: {}", customer.getId());
        return mapToResponse(customer);
    }
    
    @Transactional
    public CustomerResponse updateCustomer(Long id, UpdateCustomerRequest request) {
        log.info("Updating customer: {}", id);
        
        Customer customer = customerRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("Customer not found with id: " + id));
        
        if (request.getFullName() != null) {
            customer.setFullName(request.getFullName());
        }
        
        if (request.getEmail() != null && !request.getEmail().equals(customer.getEmail())) {
            if (customerRepository.existsByEmail(request.getEmail())) {
                throw new RuntimeException("Email already exists: " + request.getEmail());
            }
            customer.setEmail(request.getEmail());
        }
        
        if (request.getPhoneNumber() != null && !request.getPhoneNumber().equals(customer.getPhoneNumber())) {
            if (customerRepository.existsByPhoneNumber(request.getPhoneNumber())) {
                throw new RuntimeException("Phone number already exists: " + request.getPhoneNumber());
            }
            customer.setPhoneNumber(request.getPhoneNumber());
        }
        
        if (request.getAddress() != null) {
            customer.setAddress(request.getAddress());
        }
        
        if (request.getStatus() != null) {
            try {
                customer.setStatus(Customer.CustomerStatus.valueOf(request.getStatus()));
            } catch (IllegalArgumentException e) {
                throw new RuntimeException("Invalid status: " + request.getStatus());
            }
        }
        
        customer = customerRepository.save(customer);
        log.info("Customer updated successfully: {}", id);
        return mapToResponse(customer);
    }
    
    @Transactional
    public void deleteCustomer(Long id) {
        log.info("Deleting customer: {}", id);
        
        if (!customerRepository.existsById(id)) {
            throw new RuntimeException("Customer not found with id: " + id);
        }
        
        customerRepository.deleteById(id);
        log.info("Customer deleted successfully: {}", id);
    }
    
    private CustomerResponse mapToResponse(Customer customer) {
        return CustomerResponse.builder()
            .id(customer.getId())
            .fullName(customer.getFullName())
            .email(customer.getEmail())
            .phoneNumber(customer.getPhoneNumber())
            .address(customer.getAddress())
            .identityNumber(customer.getIdentityNumber())
            .status(customer.getStatus().name())
            .customerType(customer.getCustomerType() != null ? customer.getCustomerType().name() : "STANDARD")
            .createdAt(customer.getCreatedAt())
            .updatedAt(customer.getUpdatedAt())
            .build();
    }
    
    /**
     * Tự động cập nhật customer_type dựa trên tổng số dư
     * VIP: Tổng số dư >= 1 tỷ VNĐ
     * STANDARD: Tổng số dư < 1 tỷ VNĐ
     */
    @Transactional
    public void updateCustomerType(Long customerId) {
        Customer customer = customerRepository.findById(customerId)
            .orElseThrow(() -> new RuntimeException("Customer not found with id: " + customerId));
        
        // Tính tổng số dư tất cả tài khoản
        List<Account> accounts = accountRepository.findByCustomerId(customerId);
        java.math.BigDecimal totalBalance = accounts.stream()
            .map(Account::getBalance)
            .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
        
        // Cập nhật customer_type
        Customer.CustomerType newType = totalBalance.compareTo(new java.math.BigDecimal("1000000000.00")) >= 0
            ? Customer.CustomerType.VIP
            : Customer.CustomerType.STANDARD;
        
        if (customer.getCustomerType() != newType) {
            customer.setCustomerType(newType);
            customerRepository.save(customer);
            log.info("Updated customer {} type to {} (total balance: {})", customerId, newType, totalBalance);
        }
    }
}

