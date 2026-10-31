package com.sahil.ledger_module.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.webmvc.autoconfigure.WebMvcProperties.Apiversion.Use;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sahil.ledger_module.exception.InsufficientFundsException;
import com.sahil.ledger_module.model.Account;
import com.sahil.ledger_module.model.TransactionHistory;
import com.sahil.ledger_module.model.TransactionType;
import com.sahil.ledger_module.repository.AccountRepository;
import com.sahil.ledger_module.repository.TransactionHistoryRepository;

import com.sahil.ledger_module.dto.AccountResponse;
import com.sahil.ledger_module.dto.TransactionHistoryResponse;

import com.sahil.ledger_module.exception.AccountNotFoundException;
import com.sahil.ledger_module.exception.DuplicateAccountException;
import com.sahil.ledger_module.exception.InconsistentDataException;

@Service
public class LedgerService {
    

    private final AccountRepository accountRepository;

    private final TransactionHistoryRepository historyRepository;

    public LedgerService(AccountRepository accountRepository,
                            TransactionHistoryRepository historyRepository) {

        this.accountRepository = accountRepository;
        this.historyRepository = historyRepository;
    }

    private static final Logger logger = LoggerFactory.getLogger(LedgerService.class);

    @Transactional
    public void transferMoney(String fromAccountName, String toAccountName, BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InconsistentDataException("Transfer amount must be greater than zero.");
        }

        if (fromAccountName.equals(toAccountName)) {
            throw new InconsistentDataException("Cannot transfer money to the same account.");
        }

        logger.info(
            "Transfer request received | from={} | to={} | amount={}",
            fromAccountName,
            toAccountName,
            amount
        );
        
        // DETERMINISTIC LOCK ORDERING TO PREVENT DEADLOCKS:
        // Always lock account names in strict alphabetical order so concurrent transfers
        // (e.g., Alice->Bob and Bob->Alice) acquire locks in the exact same sequence.
        boolean fromFirst = fromAccountName.compareTo(toAccountName) < 0;
        String firstToLock = fromFirst ? fromAccountName : toAccountName;
        String secondToLock = fromFirst ? toAccountName : fromAccountName;

        // CRITICAL CHANGE: Use findByAccountNameWithLock to trigger Pessimistic Locking
        Account firstAccount = accountRepository.findByAccountNameWithLock(firstToLock)
            .orElseThrow(() -> new AccountNotFoundException(firstToLock));

        Account secondAccount = accountRepository.findByAccountNameWithLock(secondToLock)
            .orElseThrow(() -> new AccountNotFoundException(secondToLock));

        // Assign 'fromAccount' and 'toAccount' back to their respective objects for business logic execution
        Account fromAccount = fromFirst ? firstAccount : secondAccount;
        Account toAccount = fromFirst ? secondAccount : firstAccount;

        // .getBalance() and .setBalance() comes from Account.java Lombok generated getter(also called accessor) and setter (also called mutator) methods for the balance field.    
        if (fromAccount.getBalance().compareTo(amount) < 0) {

        logger.warn(
                "Transfer rejected | account={} | availableBalance={} | requestedAmount={}",
                fromAccountName,
                fromAccount.getBalance(),
                amount
        );

        throw new InsufficientFundsException(
                "Insufficient funds for account: " + fromAccountName
        );
    }

        
        fromAccount.setBalance(fromAccount.getBalance().subtract(amount));
        toAccount.setBalance(toAccount.getBalance().add(amount));

        //.negate() A built-in BigDecimal method that reverses the mathematical sign of the number, turning a positive value into its negative counterpart (or vice versa).

        // Example: If amount is 100.00, calling amount.negate() returns -100.00, allowing the transaction history audit log to explicitly record a debit as a negative monetary change.
        
        TransactionHistory debitRecord = new TransactionHistory(
            fromAccount, amount.negate(), TransactionType.DEBIT, "Transfer to " + toAccountName);
        
        TransactionHistory creditRecord = new TransactionHistory(
            toAccount, amount, TransactionType.CREDIT, "Transfer from " + fromAccountName);

        historyRepository.save(debitRecord);    // How .save storing 4 fields of debitRecord. check doc and TransactionHistory.java file. and also, TransactionHistoryRepository.java file.
        historyRepository.save(creditRecord);

        accountRepository.save(fromAccount);    // fromAccount doesnt just store only accountName field in Account.java, it stores all fields, see doc
        accountRepository.save(toAccount);      // also check Line 55.
        logger.info(
            "Transfer completed successfully | from={} | to={} | amount={}",
            fromAccountName,
            toAccountName,
            amount
    );
    }

   public void createAccount(String name, BigDecimal balance) {

        if (accountRepository.findByAccountName(name).isPresent()) {
            logger.warn(
                "Duplicate account creation attempted | account={}",
                name
            );
            
            throw new DuplicateAccountException(name);
        }

        Account account = new Account();
        account.setAccountName(name);
        account.setBalance(balance);

        accountRepository.save(account);
        logger.info(
            "Account created successfully | account={} | balance={}",
            name,
            balance
        );
    }

    // Fetches filtered transaction records from the database, 
    // transforms them into clean DTOs, and returns a safe list for the API client.

    // ### Why We Use This Method:
    // * **Targeted Filtering:** It allows API clients (like a frontend dashboard or mobile app) to request specific slices of transaction history—such as viewing *only* DEBITs or *only* CREDITs for an account—instead of loading everything blindly.
    // * **DTO Separation & Security:** It decouples your database entities from the outside world. By mapping raw database records to response objects, you ensure internal database structures or sensitive fields aren't accidentally exposed to API users.
    public List<TransactionHistoryResponse> getFilteredHistory(Long accountId, TransactionType type) {

        return historyRepository.findByAccountIdAndType(accountId, type)
                .stream()
                .map(this::mapToTransactionHistoryResponse)
                .collect(Collectors.toList());
    }

    // Fetches a paginated slice of transaction history for an account
    public Page<TransactionHistoryResponse> getPaginatedHistory(Long accountId, Pageable pageable) {

        return historyRepository.findByAccountId(accountId, pageable)
                .map(this::mapToTransactionHistoryResponse);
    }

    // Fetches an account by name (unlocked), throws an exception if it doesn't exist, 
    // and maps the entity to an AccountResponse DTO.
    public AccountResponse getAccount(String accountName) {

        Account account = accountRepository.findByAccountName(accountName)
            .orElseThrow(() -> new AccountNotFoundException(accountName));

        return new AccountResponse(
                account.getId(),
                account.getAccountName(),
                account.getBalance()
        );
    }

    // getHistory fetches both CREDIT and DEBIT transaction records (general purpose), but getFilteredHistory() in line 133 is more efficient if you only need one type of transaction (CREDIT or DEBIT) for a specific account.
    public List<TransactionHistoryResponse> getHistory(Long accountId) {

        return historyRepository.findByAccountId(accountId)
                .stream()
                .map(this::mapToTransactionHistoryResponse)
                .collect(Collectors.toList());
    }

    private TransactionHistoryResponse mapToTransactionHistoryResponse(TransactionHistory history) {

        //creates a new TransactionHistoryResponse object to use getters to pull specific data from the TransactionHistory entity and package it into a clean DTO for API response.
        return new TransactionHistoryResponse(
                history.getId(),
                history.getAmount(),
                history.getType(),
                history.getDescription(),
                history.getCreatedAt()
        );
}
}