package techlab.Mock.Fintech.Project.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransactionStatementResponse {

    private String accountNumber;
    private LocalDateTime fromDate;
    private LocalDateTime toDate;

    private List<TransactionResponse> transactions;

    private BigDecimal totalOutgoingAmount;
    private BigDecimal totalIncomingAmount;
    private BigDecimal totalFee;
}

