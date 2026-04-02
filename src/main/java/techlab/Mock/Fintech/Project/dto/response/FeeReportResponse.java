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
public class FeeReportResponse {

    private LocalDate fromDate;
    private LocalDate toDate;

    private long totalTransactions;
    private BigDecimal totalAmount;
    private BigDecimal totalFee;
}

