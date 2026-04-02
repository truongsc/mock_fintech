package techlab.Mock.Fintech.Project.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import techlab.Mock.Fintech.Project.dto.request.TransferRequest;
import techlab.Mock.Fintech.Project.dto.response.ApiResponse;
import techlab.Mock.Fintech.Project.dto.response.EodSummaryResponse;
import techlab.Mock.Fintech.Project.dto.response.FeeReportResponse;
import techlab.Mock.Fintech.Project.dto.response.TransactionResponse;
import techlab.Mock.Fintech.Project.dto.response.TransactionStatementResponse;
import techlab.Mock.Fintech.Project.service.TransactionService;

@RestController
@RequestMapping("/api/transactions")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Transactions", description = "API quản lý giao dịch chuyển tiền")
public class TransactionController {
    
    private final TransactionService transactionService;
    
    @Operation(
            summary = "Thực hiện chuyển tiền",
            description = "Chuyển tiền từ tài khoản nguồn đến tài khoản đích. " +
                    "Hệ thống sẽ validate business rules trước khi thực hiện giao dịch."
    )
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Chuyển tiền thành công"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Lỗi validation hoặc business rule violation"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Lỗi hệ thống")
    })
    @PostMapping("/transfer")
    public ResponseEntity<ApiResponse<TransactionResponse>> transfer(
            @Valid @RequestBody TransferRequest request) {
        log.info("POST /api/transactions/transfer - Processing transfer: {} -> {}, amount: {}", 
            request.getFromAccountNumber(), request.getToAccountNumber(), request.getAmount());
        
        TransactionResponse transaction = transactionService.transfer(request);
        return ResponseEntity.ok(ApiResponse.success("Transfer completed successfully", transaction));
    }
    
    @Operation(
            summary = "Lấy giao dịch theo ID",
            description = "Lấy thông tin chi tiết của một giao dịch theo ID"
    )
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Tìm thấy giao dịch"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Không tìm thấy giao dịch")
    })
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TransactionResponse>> getTransactionById(
            @Parameter(description = "ID của giao dịch", required = true)
            @PathVariable Long id) {
        log.info("GET /api/transactions/{} - Getting transaction by id", id);
        TransactionResponse transaction = transactionService.getTransactionById(id);
        return ResponseEntity.ok(ApiResponse.success(transaction));
    }
    
    @Operation(
            summary = "Lấy tất cả giao dịch",
            description = "Lấy danh sách tất cả các giao dịch trong hệ thống (SUCCESS, PENDING, FAILED)"
    )
    @GetMapping
    public ResponseEntity<ApiResponse<java.util.List<TransactionResponse>>> getAllTransactions() {
        log.info("GET /api/transactions - Getting all transactions");
        var transactions = transactionService.getAllTransactions();
        return ResponseEntity.ok(ApiResponse.success(transactions));
    }
    
    @Operation(
            summary = "Lấy giao dịch theo số tài khoản",
            description = "Lấy tất cả giao dịch (cả gửi và nhận) của một tài khoản"
    )
    @GetMapping("/account/{accountNumber}")
    public ResponseEntity<ApiResponse<java.util.List<TransactionResponse>>> getTransactionsByAccount(
            @Parameter(description = "Số tài khoản", required = true)
            @PathVariable String accountNumber) {
        log.info("GET /api/transactions/account/{} - Getting transactions by account", accountNumber);
        var transactions = transactionService.getTransactionsByAccount(accountNumber);
        return ResponseEntity.ok(ApiResponse.success(transactions));
    }

    @Operation(
            summary = "Sao kê giao dịch theo kỳ",
            description = "Lấy danh sách giao dịch (gửi/nhận) của một tài khoản trong khoảng thời gian chỉ định"
    )
    @GetMapping("/statement")
    public ResponseEntity<ApiResponse<TransactionStatementResponse>> getStatement(
            @RequestParam String accountNumber,
            @RequestParam("from") java.time.LocalDateTime from,
            @RequestParam("to") java.time.LocalDateTime to
    ) {
        log.info("GET /api/transactions/statement - account={}, from={}, to={}", accountNumber, from, to);
        TransactionStatementResponse statement =
                transactionService.getStatementByAccountAndPeriod(accountNumber, from, to);
        return ResponseEntity.ok(ApiResponse.success(statement));
    }

    @Operation(
            summary = "Báo cáo tổng hợp phí giao dịch",
            description = "Tổng hợp số giao dịch, tổng số tiền và tổng phí trong khoảng ngày chỉ định (SUCCESS)"
    )
    @GetMapping("/fee-report")
    public ResponseEntity<ApiResponse<FeeReportResponse>> getFeeReport(
            @RequestParam("from") java.time.LocalDate from,
            @RequestParam("to") java.time.LocalDate to
    ) {
        log.info("GET /api/transactions/fee-report - from={}, to={}", from, to);
        FeeReportResponse report = transactionService.getFeeReport(from, to);
        return ResponseEntity.ok(ApiResponse.success(report));
    }

    @Operation(
            summary = "Tổng hợp giao dịch cuối ngày (EOD Summary)",
            description = "Tổng hợp số lượng giao dịch, tổng số tiền và tổng phí trong một ngày làm việc"
    )
    @GetMapping("/eod-summary")
    public ResponseEntity<ApiResponse<EodSummaryResponse>> getEodSummary(
            @RequestParam("date") java.time.LocalDate date
    ) {
        log.info("GET /api/transactions/eod-summary - date={}", date);
        EodSummaryResponse summary = transactionService.getEodSummary(date);
        return ResponseEntity.ok(ApiResponse.success(summary));
    }
    
    @Operation(
            summary = "Lấy giao dịch theo mã giao dịch",
            description = "Lấy thông tin giao dịch theo transaction code (unique)"
    )
    @GetMapping("/code/{transactionCode}")
    public ResponseEntity<ApiResponse<TransactionResponse>> getTransactionByCode(
            @Parameter(description = "Mã giao dịch (transaction code)", required = true)
            @PathVariable String transactionCode) {
        log.info("GET /api/transactions/code/{} - Getting transaction by code", transactionCode);
        TransactionResponse transaction = transactionService.getTransactionByCode(transactionCode);
        return ResponseEntity.ok(ApiResponse.success(transaction));
    }
}

