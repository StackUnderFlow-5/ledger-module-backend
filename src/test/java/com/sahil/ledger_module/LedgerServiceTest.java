package com.sahil.ledger_module;

import java.math.BigDecimal;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Future;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.support.TransactionTemplate;

import com.sahil.ledger_module.exception.InsufficientFundsException;
import com.sahil.ledger_module.model.Account;
import com.sahil.ledger_module.repository.AccountRepository;
import com.sahil.ledger_module.repository.TransactionHistoryRepository;
import com.sahil.ledger_module.service.LedgerService;
import com.sahil.ledger_module.exception.AccountNotFoundException;
import com.sahil.ledger_module.exception.DuplicateAccountException;

@SpringBootTest
public class LedgerServiceTest {

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TransactionHistoryRepository historyRepository;

    @Autowired
    private LedgerService ledgerService;

    @Autowired
    private TransactionTemplate transactionTemplate; // This is the secret to fixing the error

    @BeforeEach
    void setUp() {
        // We use the template to ensure the setup happens in a transaction
        transactionTemplate.execute(status -> {
            historyRepository.deleteAll();
            accountRepository.deleteAll();
            accountRepository.save(new Account(null, "Alice", new BigDecimal("1000.00")));
            accountRepository.save(new Account(null, "Bob", new BigDecimal("500.00")));
            accountRepository.save(new Account(null, "OtherAccount", new BigDecimal("0.00")));
            return null;
        });
    }

    @Test
    void testSuccessfulTransfer() {
        ledgerService.transferMoney("Alice", "Bob", new BigDecimal("200.00"));

        transactionTemplate.execute(status -> {
            Account updatedAlice = accountRepository.findByAccountName("Alice").get();
            assertEquals(0, new BigDecimal("800.00").compareTo(updatedAlice.getBalance()));
            return null;
        });
    }

    @Test
    void testInsufficientFunds() {

        assertThrows(
                InsufficientFundsException.class,
                () -> ledgerService.transferMoney(
                        "Bob",
                        "Alice",
                        new BigDecimal("1000.00")
                )
        );
    }

    @Test
    void testAccountNotFound() {

        assertThrows(
                AccountNotFoundException.class,
                () -> ledgerService.transferMoney(
                        "Unknown",
                        "Alice",
                        new BigDecimal("100.00")
                )
        );
    }

    @Test
    void testDuplicateAccountCreation() {

        assertThrows(
                DuplicateAccountException.class,
                () -> ledgerService.createAccount(
                        "Alice",
                        new BigDecimal("500.00")
                )
        );
    }

    @Test
    void testCreateAccount() {

        ledgerService.createAccount(
                "Charlie",
                new BigDecimal("1500.00")
        );

        Account account = accountRepository.findByAccountName("Charlie").orElseThrow();

        assertEquals(
                0,
                new BigDecimal("1500.00").compareTo(account.getBalance())
        );
    }

    @Test
    void testConcurrencyWithThreads() throws InterruptedException {

        String name = "Sahil_Stress";

        BigDecimal startingBalance = new BigDecimal("150000.00"); // Feel free to change this anytime // Determines the maximum possible successful transfers: startingBalance / amountToWithdraw (e.g., ₹15,000 / ₹10 = 1,500 successful transfers; ₹150,000 / ₹10 = 15,000 successful transfers). Any remaining tasks fail with InsufficientFundsException once the balance is exhausted.

        int threadCount = 15000;
        BigDecimal amountToWithdraw = new BigDecimal("10.00");  // Feel free to change this anytime

        // 1. Initialize the account with your starting balance
        transactionTemplate.execute(status -> {
            accountRepository.save(new Account(null, name, startingBalance));
            return null;
        });

        CountDownLatch latch = new CountDownLatch(1);
        int workerCount = 100;                                  // 15k tasks submitted but only 100 threads will be working concurrently to avoid overwhelming the system.
        ExecutorService service = Executors.newFixedThreadPool(workerCount);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);
        AtomicInteger unexpectedFailureCount = new AtomicInteger(0);

        List<Future<?>> futures = new ArrayList<>();

        // 2. Fire the concurrent transfer tasks
        for (int i = 0; i < threadCount; i++) {
            futures.add(service.submit(() -> {
                try {
                    latch.await();

                    ledgerService.transferMoney(
                            name,
                            "OtherAccount",
                            amountToWithdraw
                    );

                    successCount.incrementAndGet();

                } catch (InsufficientFundsException e) {
                    failureCount.incrementAndGet();

                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    unexpectedFailureCount.incrementAndGet();
                    throw new RuntimeException("Transfer task interrupted", e);

                } catch (Exception e) {
                    unexpectedFailureCount.incrementAndGet();
                    throw new RuntimeException("Unexpected transfer failure", e);
                }
            }));
        }

        latch.countDown();
        service.shutdown();

        boolean terminated = service.awaitTermination(120, TimeUnit.SECONDS);

        if (!terminated) {
            service.shutdownNow();
            throw new AssertionError(
                    "Transfer tasks did not finish within 120 seconds."
            );
        }

        for (Future<?> future : futures) {
            try {
                future.get();
            } catch (java.util.concurrent.ExecutionException e) {
                System.err.println("Transfer task failed: " + e.getCause());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw e;
            }
        }

        // 3. Dynamically calculate expected results mathematically
        int maxPossibleByFunds = startingBalance
                .divide(amountToWithdraw, 0, java.math.RoundingMode.DOWN)
                .intValue();

        int expectedSuccesses = Math.min(threadCount, maxPossibleByFunds);
        int expectedFailures = threadCount - expectedSuccesses;

        BigDecimal expectedFinalBalance = startingBalance.subtract(
                amountToWithdraw.multiply(BigDecimal.valueOf(expectedSuccesses))
        );

        // 4. Fetch the actual final state from the database
        transactionTemplate.execute(status -> {
            Account finalAccount = accountRepository
                    .findByAccountName(name)
                    .orElseThrow();

            System.out.println("------------------------------------");
            System.out.println("Submitted Tasks : " + threadCount);
            System.out.println("Expected Success: " + expectedSuccesses
                    + " | Actual Success: " + successCount.get());
            System.out.println("Expected Fail   : " + expectedFailures
                    + " | Actual Fail   : " + failureCount.get());
            System.out.println("Unexpected Errors: " + unexpectedFailureCount.get());
            System.out.println("Expected Balance: " + expectedFinalBalance);
            System.out.println("Actual Balance  : " + finalAccount.getBalance());
            System.out.println("------------------------------------");

            // 5. Assertions
            assertEquals(
                    0,
                    unexpectedFailureCount.get(),
                    "Unexpected exceptions occurred during transfers."
            );

            assertEquals(
                    expectedSuccesses,
                    successCount.get(),
                    "Successful transfer count mismatch."
            );

            assertEquals(
                    expectedFailures,
                    failureCount.get(),
                    "Failed transfer count mismatch."
            );

            assertEquals(
                    0,
                    expectedFinalBalance.compareTo(finalAccount.getBalance()),
                    "Final balance mismatch after concurrent transfers."
            );

            // NEW: check that no money was created or lost
            Account otherAccount = accountRepository.findByAccountName("OtherAccount").orElseThrow();
            BigDecimal totalAfter = finalAccount.getBalance().add(otherAccount.getBalance());

            assertEquals(
                    0,
                    startingBalance.compareTo(totalAfter),
                    "Money was created or lost during transfers."
            );

            return null;
        });
   }
}