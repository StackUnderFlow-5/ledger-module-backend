package com.sahil.ledger_module.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.sahil.ledger_module.model.Account;

import jakarta.persistence.LockModeType;

@Repository
public interface AccountRepository extends JpaRepository<Account, Long> {   // same like TransactionHistoryRepository.java file, Account (in <Account,Long>) is the entity class (check Account.java file, the 3 fields), Long is the type of the primary key (id) of the entity.

    // Keep this for LedgerService ONLY (updates/transfers)
    @Lock(LockModeType.PESSIMISTIC_WRITE) 
    @Query("SELECT a FROM Account a WHERE a.accountName = :accountName") 
    Optional<Account> findByAccountNameWithLock(@Param("accountName") String accountName);  // String accountName doesnt means only accountName is searched, it it looks up the account by its name in the database, locks the row, and returns the entire row (all columns: id, account_name, and balance) packaged neatly inside the Account Java object. 

    // Use this for LedgerController (simple viewing)
    Optional<Account> findByAccountName(String accountName); 
}