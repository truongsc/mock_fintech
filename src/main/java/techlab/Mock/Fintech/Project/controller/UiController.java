package techlab.Mock.Fintech.Project.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import techlab.Mock.Fintech.Project.service.AccountService;
import techlab.Mock.Fintech.Project.service.CustomerService;
import techlab.Mock.Fintech.Project.service.TransactionService;

@Controller
@RequestMapping("/ui")
@RequiredArgsConstructor
@Slf4j
public class UiController {

    private final CustomerService customerService;
    private final AccountService accountService;
    private final TransactionService transactionService;

    @GetMapping({"", "/"})
    public String home() {
        return "redirect:/ui/transfer";
    }

    @GetMapping("/customers")
    public String customers(Model model) {
        model.addAttribute("customers", customerService.getAllCustomers());
        return "customers";
    }

    @GetMapping("/accounts")
    public String accounts(Model model) {
        model.addAttribute("accounts", accountService.getAllAccounts());
        // Chỉ hiển thị khách hàng chưa có tài khoản hoặc chỉ có 1 loại tài khoản
        model.addAttribute("customers", customerService.getCustomersAvailableForAccountCreation());
        return "accounts";
    }

    @GetMapping("/transactions")
    public String transactions(Model model) {
        // Lấy cả giao dịch SUCCESS/PENDING từ transactions và FAILED từ audit table
        model.addAttribute("transactions", transactionService.getAllTransactionsIncludingFailed());
        return "transactions";
    }

    @GetMapping("/transfer")
    public String transfer() {
        return "transfer";
    }

    @GetMapping("/statement")
    public String statement() {
        return "statement";
    }

    @GetMapping("/fee-report")
    public String feeReport() {
        return "fee-report";
    }

    @GetMapping("/eod-summary")
    public String eodSummary() {
        return "eod-summary";
    }
}
