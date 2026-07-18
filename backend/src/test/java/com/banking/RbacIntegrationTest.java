package com.banking;

import com.banking.dto.*;
import com.banking.model.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class RbacIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private com.banking.repository.UserRepository userRepository;

    @Autowired
    private com.banking.repository.AccountRepository accountRepository;

    @Autowired
    private com.banking.repository.TransactionRepository transactionRepository;

    @Autowired
    private com.banking.repository.AccountRequestRepository accountRequestRepository;

    @org.junit.jupiter.api.BeforeEach
    public void cleanDatabase() {
        restTemplate.getRestTemplate().setRequestFactory(new org.springframework.http.client.JdkClientHttpRequestFactory());
        transactionRepository.deleteAll();
        accountRequestRepository.deleteAll();
        accountRepository.deleteAll();
        userRepository.findAll().forEach(user -> {
            if (!"Admin".equals(user.getUsername())) {
                userRepository.delete(user);
            }
        });
    }

    private String registerAndGetToken(String username, String password) {
        AuthRequest req = new AuthRequest(username, password);
        ResponseEntity<AuthResponse> response = restTemplate.postForEntity("/api/auth/register", req, AuthResponse.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        return response.getBody().getToken();
    }

    private String loginAndGetToken(String username, String password) {
        AuthRequest req = new AuthRequest(username, password);
        ResponseEntity<AuthResponse> response = restTemplate.postForEntity("/api/auth/login", req, AuthResponse.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        return response.getBody().getToken();
    }

    private Long extractUserId(String username, String password) {
        AuthRequest req = new AuthRequest(username, password);
        ResponseEntity<AuthResponse> response = restTemplate.postForEntity("/api/auth/login", req, AuthResponse.class);
        return response.getBody().getUserId();
    }

    @Test
    public void testCustomerAccountCreationCapAndRequestOverage() {
        String customerToken = registerAndGetToken("customer_cap_test", "pass123");
        Long customerId = extractUserId("customer_cap_test", "pass123");

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(customerToken);

        // 1. Create accounts 1-3 successfully
        for (int i = 1; i <= 3; i++) {
            CreateAccountRequest req = new CreateAccountRequest();
            req.setAccountNumber("300000000" + i);
            req.setAccountHolderName("Cap Test User");
            req.setAccountType("Savings");
            HttpEntity<CreateAccountRequest> entity = new HttpEntity<>(req, headers);
            ResponseEntity<Account> response = restTemplate.exchange("/api/accounts", HttpMethod.POST, entity, Account.class);
            assertEquals(HttpStatus.CREATED, response.getStatusCode());
            assertEquals("ACTIVE", response.getBody().getStatus());
            assertEquals(500.00, response.getBody().getBalance());
        }

        // 2. The 4th account creation attempt should return 409
        CreateAccountRequest req4 = new CreateAccountRequest();
        req4.setAccountNumber("3000000004");
        req4.setAccountHolderName("Cap Test User");
        req4.setAccountType("Savings");
        HttpEntity<CreateAccountRequest> entity4 = new HttpEntity<>(req4, headers);
        ResponseEntity<String> response4 = restTemplate.exchange("/api/accounts", HttpMethod.POST, entity4, String.class);
        assertEquals(HttpStatus.CONFLICT, response4.getStatusCode());
        assertTrue(response4.getBody().contains("/api/account-requests"));

        // 3. Customer under cap or not at cap check (we will register another user to test submitting under cap fails)
        String customer2Token = registerAndGetToken("customer_under_cap", "pass123");
        HttpHeaders headers2 = new HttpHeaders();
        headers2.setBearerAuth(customer2Token);

        AccountRequestSubmitDTO submitUnderCap = new AccountRequestSubmitDTO();
        submitUnderCap.setReason("Need more accounts");
        HttpEntity<AccountRequestSubmitDTO> underCapEntity = new HttpEntity<>(submitUnderCap, headers2);
        ResponseEntity<String> underCapResponse = restTemplate.exchange("/api/account-requests", HttpMethod.POST, underCapEntity, String.class);
        assertEquals(HttpStatus.CONFLICT, underCapResponse.getStatusCode()); // Under cap request rejected

        // 4. Customer at cap submits a request
        AccountRequestSubmitDTO submitDTO = new AccountRequestSubmitDTO();
        submitDTO.setReason("Need business accounts");
        HttpEntity<AccountRequestSubmitDTO> submitEntity = new HttpEntity<>(submitDTO, headers);
        ResponseEntity<AccountRequest> submitResponse = restTemplate.exchange("/api/account-requests", HttpMethod.POST, submitEntity, AccountRequest.class);
        assertEquals(HttpStatus.CREATED, submitResponse.getStatusCode());
        assertEquals(AccountRequestStatus.PENDING, submitResponse.getBody().getStatus());
        Long requestId = submitResponse.getBody().getId();

        // 5. Customer submitting a second request while one is pending should fail with 409
        ResponseEntity<String> secondReqResponse = restTemplate.exchange("/api/account-requests", HttpMethod.POST, submitEntity, String.class);
        assertEquals(HttpStatus.CONFLICT, secondReqResponse.getStatusCode());

        // 6. Customer cannot PATCH a request (403)
        AccountRequestReviewDTO reviewDTO = new AccountRequestReviewDTO();
        reviewDTO.setStatus("APPROVED");
        reviewDTO.setAccountNumber("3000000005");
        reviewDTO.setAccountHolderName("Cap Test User");
        reviewDTO.setAccountType("Checking");
        HttpEntity<AccountRequestReviewDTO> patchEntity = new HttpEntity<>(reviewDTO, headers);
        ResponseEntity<String> patchResponse = restTemplate.exchange("/api/account-requests/" + requestId, HttpMethod.PATCH, patchEntity, String.class);
        assertEquals(HttpStatus.FORBIDDEN, patchResponse.getStatusCode());

        // 7. Customer cannot view another customer's request (403)
        ResponseEntity<String> viewOtherRequestResponse = restTemplate.exchange("/api/account-requests/" + requestId, HttpMethod.GET, underCapEntity, String.class);
        assertEquals(HttpStatus.FORBIDDEN, viewOtherRequestResponse.getStatusCode());

        // 8. Admin approves the request
        String adminToken = loginAndGetToken("Admin", "Admin@123");
        HttpHeaders adminHeaders = new HttpHeaders();
        adminHeaders.setBearerAuth(adminToken);
        HttpEntity<AccountRequestReviewDTO> adminPatchEntity = new HttpEntity<>(reviewDTO, adminHeaders);
        ResponseEntity<AccountRequest> adminReviewResponse = restTemplate.exchange("/api/account-requests/" + requestId, HttpMethod.PATCH, adminPatchEntity, AccountRequest.class);
        assertEquals(HttpStatus.OK, adminReviewResponse.getStatusCode());
        assertEquals(AccountRequestStatus.APPROVED, adminReviewResponse.getBody().getStatus());
        assertNotNull(adminReviewResponse.getBody().getResultingAccountId());

        // 9. Admin denying a request (Let's check denial flow on another user)
        // Let's create accounts 1-3 for customer_under_cap to bring them to cap
        for (int i = 1; i <= 3; i++) {
            CreateAccountRequest req = new CreateAccountRequest();
            req.setAccountNumber("400000000" + i);
            req.setAccountHolderName("Under Cap User");
            req.setAccountType("Savings");
            HttpEntity<CreateAccountRequest> entity = new HttpEntity<>(req, headers2);
            ResponseEntity<Account> response = restTemplate.exchange("/api/accounts", HttpMethod.POST, entity, Account.class);
            assertEquals(HttpStatus.CREATED, response.getStatusCode());
        }
        // Submit request for user 2
        ResponseEntity<AccountRequest> user2Request = restTemplate.exchange("/api/account-requests", HttpMethod.POST, underCapEntity, AccountRequest.class);
        assertEquals(HttpStatus.CREATED, user2Request.getStatusCode());
        Long req2Id = user2Request.getBody().getId();

        // Admin denies it
        AccountRequestReviewDTO denyDTO = new AccountRequestReviewDTO();
        denyDTO.setStatus("DENIED");
        denyDTO.setAdminNote("Denied for safety");
        HttpEntity<AccountRequestReviewDTO> adminDenyEntity = new HttpEntity<>(denyDTO, adminHeaders);
        ResponseEntity<AccountRequest> adminDenyResponse = restTemplate.exchange("/api/account-requests/" + req2Id, HttpMethod.PATCH, adminDenyEntity, AccountRequest.class);
        assertEquals(HttpStatus.OK, adminDenyResponse.getStatusCode());
        assertEquals(AccountRequestStatus.DENIED, adminDenyResponse.getBody().getStatus());
    }

    @Test
    public void testAdminCanCreateAccount() {
        String adminToken = loginAndGetToken("Admin", "Admin@123");
        String customerToken = registerAndGetToken("customer_admin_create", "pass123");
        Long customerId = extractUserId("customer_admin_create", "pass123");

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(adminToken);

        CreateAccountRequest req = new CreateAccountRequest();
        req.setUserId(customerId);
        req.setAccountNumber("5000000001");
        req.setAccountHolderName("Admin Created");
        req.setAccountType("Savings");

        HttpEntity<CreateAccountRequest> entity = new HttpEntity<>(req, headers);
        ResponseEntity<Map> response = restTemplate.exchange("/api/accounts", HttpMethod.POST, entity, Map.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals(500.00, (Double) response.getBody().get("balance"), 0.01);
    }

    @Test
    public void testCustomerCannotAccessAnotherCustomersAccountOrAudit() {
        String adminToken = loginAndGetToken("Admin", "Admin@123");
        String customerTokenA = registerAndGetToken("customer_a", "pass123");
        Long customerAId = extractUserId("customer_a", "pass123");
        String customerTokenB = registerAndGetToken("customer_b", "pass123");

        // Admin creates account for customer A
        HttpHeaders adminHeaders = new HttpHeaders();
        adminHeaders.setBearerAuth(adminToken);
        CreateAccountRequest req = new CreateAccountRequest();
        req.setUserId(customerAId);
        req.setAccountNumber("6000000001");
        req.setAccountHolderName("Customer A");
        req.setAccountType("Savings");
        HttpEntity<CreateAccountRequest> createEntity = new HttpEntity<>(req, adminHeaders);
        ResponseEntity<Account> createResponse = restTemplate.exchange("/api/accounts", HttpMethod.POST, createEntity, Account.class);
        Long accountId = createResponse.getBody().getAccountId();
        String accountNumber = createResponse.getBody().getAccountNumber();

        // Customer B tries to access Customer A's account details via old endpoint (should get FORBIDDEN)
        HttpHeaders customerBHeaders = new HttpHeaders();
        customerBHeaders.setBearerAuth(customerTokenB);
        HttpEntity<Void> getEntity = new HttpEntity<>(customerBHeaders);
        ResponseEntity<String> getResponse = restTemplate.exchange("/api/accounts/" + accountId, HttpMethod.GET, getEntity, String.class);
        assertEquals(HttpStatus.FORBIDDEN, getResponse.getStatusCode());

        // Customer B tries to view Customer A's account audit log via old endpoint (should get FORBIDDEN)
        ResponseEntity<String> getAuditResponse = restTemplate.exchange("/api/accounts/" + accountId + "/audit", HttpMethod.GET, getEntity, String.class);
        assertEquals(HttpStatus.FORBIDDEN, getAuditResponse.getStatusCode());

        // Customer B tries to access Customer A's account details via secure endpoint (should get FORBIDDEN)
        ResponseEntity<String> getSecureDetailResponse = restTemplate.exchange("/api/accounts/me/" + accountNumber, HttpMethod.GET, getEntity, String.class);
        assertEquals(HttpStatus.FORBIDDEN, getSecureDetailResponse.getStatusCode());

        // Customer B tries to view Customer A's account audit log via secure endpoint (should get FORBIDDEN)
        ResponseEntity<String> getSecureAuditResponse = restTemplate.exchange("/api/transactions/me?accountNumber=" + accountNumber, HttpMethod.GET, getEntity, String.class);
        assertEquals(HttpStatus.FORBIDDEN, getSecureAuditResponse.getStatusCode());
    }

    @Test
    public void testTransactionBalanceAfterAndSoftDeletion() {
        String customerToken = registerAndGetToken("customer_transaction_test", "pass123");
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(customerToken);

        // 1. Create source and destination accounts
        CreateAccountRequest req1 = new CreateAccountRequest();
        req1.setAccountNumber("7000000001");
        req1.setAccountHolderName("Tx Test 1");
        req1.setAccountType("Savings");
        ResponseEntity<Account> acc1Resp = restTemplate.exchange("/api/accounts", HttpMethod.POST, new HttpEntity<>(req1, headers), Account.class);
        String fromNum = acc1Resp.getBody().getAccountNumber();

        CreateAccountRequest req2 = new CreateAccountRequest();
        req2.setAccountNumber("7000000002");
        req2.setAccountHolderName("Tx Test 2");
        req2.setAccountType("Checking");
        ResponseEntity<Account> acc2Resp = restTemplate.exchange("/api/accounts", HttpMethod.POST, new HttpEntity<>(req2, headers), Account.class);
        String toNum = acc2Resp.getBody().getAccountNumber();

        // 2. Deposit $200.00 to make balance $700.00
        DepositRequest depositReq = new DepositRequest();
        depositReq.setAccountNumber(fromNum);
        depositReq.setAmount(200.00);
        depositReq.setDescription("Initial Deposit");
        ResponseEntity<Account> depositResp = restTemplate.exchange("/api/transactions/deposit", HttpMethod.POST, new HttpEntity<>(depositReq, headers), Account.class);
        assertEquals(HttpStatus.OK, depositResp.getStatusCode());
        assertEquals(700.00, depositResp.getBody().getBalance());

        // 3. Perform a transfer of $100.00 between owned accounts (leaving $600.00, >= $500.00)
        TransferRequest transferRequest = new TransferRequest();
        transferRequest.setSenderAccountNumber(fromNum);
        transferRequest.setRecipientAccountNumber(toNum);
        transferRequest.setAmount(100.00);
        transferRequest.setDescription("Self Transfer");
        ResponseEntity<Account> transferResp = restTemplate.exchange("/api/transactions/transfer", HttpMethod.POST, new HttpEntity<>(transferRequest, headers), Account.class);
        assertEquals(HttpStatus.OK, transferResp.getStatusCode());
        assertEquals(600.00, transferResp.getBody().getBalance());

        // 4. Verify balance_after on fresh transactions matches the account's running balance
        ResponseEntity<Transaction[]> transactionsResp = restTemplate.exchange("/api/transactions/me?accountNumber=" + fromNum, HttpMethod.GET, new HttpEntity<>(headers), Transaction[].class);
        assertEquals(HttpStatus.OK, transactionsResp.getStatusCode());
        Transaction[] txs = transactionsResp.getBody();
        assertEquals(2, txs.length);
        assertEquals("TRANSFER_OUT", txs[0].getTransactionType());
        assertEquals(600.00, txs[0].getBalanceAfter());
        assertEquals("DEPOSIT", txs[1].getTransactionType());
        assertEquals(700.00, txs[1].getBalanceAfter());

        // 5. A transfer with fromAccountNumber == toAccountNumber returns 400
        TransferRequest selfTransfer = new TransferRequest();
        selfTransfer.setSenderAccountNumber(fromNum);
        selfTransfer.setRecipientAccountNumber(fromNum);
        selfTransfer.setAmount(10.00);
        ResponseEntity<String> selfTransferResp = restTemplate.exchange("/api/transactions/transfer", HttpMethod.POST, new HttpEntity<>(selfTransfer, headers), String.class);
        assertEquals(HttpStatus.BAD_REQUEST, selfTransferResp.getStatusCode());

        // 6. Closing account with non-zero balance returns 409
        ResponseEntity<String> closeNonZeroResp = restTemplate.exchange("/api/accounts/me/" + fromNum, HttpMethod.DELETE, new HttpEntity<>(headers), String.class);
        assertEquals(HttpStatus.CONFLICT, closeNonZeroResp.getStatusCode());

        // 7. Withdraw remaining balance to make it zero
        WithdrawRequest withdrawReq = new WithdrawRequest();
        withdrawReq.setAccountNumber(fromNum);
        withdrawReq.setAmount(600.00);
        ResponseEntity<Account> withdrawResp = restTemplate.exchange("/api/transactions/withdraw", HttpMethod.POST, new HttpEntity<>(withdrawReq, headers), Account.class);
        assertEquals(0.00, withdrawResp.getBody().getBalance());

        // 7. Customer can close their own $0.00-balance account successfully (204)
        ResponseEntity<Void> closeSuccessResp = restTemplate.exchange("/api/accounts/me/" + fromNum, HttpMethod.DELETE, new HttpEntity<>(headers), Void.class);
        assertEquals(HttpStatus.NO_CONTENT, closeSuccessResp.getStatusCode());

        // 8. Verify status is CLOSED and operations fail
        ResponseEntity<Account> getClosedResp = restTemplate.exchange("/api/accounts/me/" + fromNum, HttpMethod.GET, new HttpEntity<>(headers), Account.class);
        assertEquals("CLOSED", getClosedResp.getBody().getStatus());

        // 9. Deposit/withdraw/transfer touching a CLOSED account returns 409
        DepositRequest closedDeposit = new DepositRequest();
        closedDeposit.setAccountNumber(fromNum);
        closedDeposit.setAmount(50.0);
        ResponseEntity<String> depositClosedResp = restTemplate.exchange("/api/transactions/deposit", HttpMethod.POST, new HttpEntity<>(closedDeposit, headers), String.class);
        assertEquals(HttpStatus.CONFLICT, depositClosedResp.getStatusCode());

        // 10. Closing already CLOSED account returns 409
        ResponseEntity<String> closeAlreadyClosedResp = restTemplate.exchange("/api/accounts/me/" + fromNum, HttpMethod.DELETE, new HttpEntity<>(headers), String.class);
        assertEquals(HttpStatus.CONFLICT, closeAlreadyClosedResp.getStatusCode());
    }
}
