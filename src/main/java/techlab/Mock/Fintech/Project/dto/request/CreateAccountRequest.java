package techlab.Mock.Fintech.Project.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateAccountRequest {
    
    @NotNull(message = "Customer ID không được để trống")
    private Long customerId;
    
    @NotBlank(message = "Số tài khoản không được để trống")
    private String accountNumber;
    
    private String accountType; // TRANSACTION hoặc SAVINGS
    
    private String status; // ACTIVE, INACTIVE, etc.
}

