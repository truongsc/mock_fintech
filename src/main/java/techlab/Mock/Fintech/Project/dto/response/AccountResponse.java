package techlab.Mock.Fintech.Project.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccountResponse {
    
    private Long id;
    private String accountNumber;
    private Long customerId;
    private String customerName;
    private BigDecimal balance;
    private String status;
    private String accountType;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

