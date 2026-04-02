package techlab.Mock.Fintech.Project.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CustomerResponse {
    
    private Long id;
    private String fullName;
    private String email;
    private String phoneNumber;
    private String address;
    private String identityNumber;
    private String status;
    private String customerType;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    
    // Thông tin về tài khoản đã có (để filter khi tạo tài khoản mới)
    private Boolean hasTransaction;
    private Boolean hasSavings;
}

