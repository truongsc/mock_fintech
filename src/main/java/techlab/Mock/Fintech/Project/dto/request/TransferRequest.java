package techlab.Mock.Fintech.Project.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TransferRequest {
    
    @NotBlank(message = "Số tài khoản nguồn không được để trống")
    private String fromAccountNumber;
    
    @NotBlank(message = "Số tài khoản đích không được để trống")
    private String toAccountNumber;
    
    @NotNull(message = "Số tiền không được để trống")
    @Positive(message = "Số tiền phải lớn hơn 0")
    private BigDecimal amount;
    
    private String description;
    
    @NotBlank(message = "Idempotency key không được để trống")
    private String idempotencyKey;
}

