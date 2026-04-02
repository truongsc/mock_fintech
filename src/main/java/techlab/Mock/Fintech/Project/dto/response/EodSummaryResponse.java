package techlab.Mock.Fintech.Project.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EodSummaryResponse {

    private LocalDate businessDate;

    private long totalTransactions;
    private long successTransactions;
    private long failedTransactions;

    private BigDecimal totalAmount;
    private BigDecimal totalFee;
}

