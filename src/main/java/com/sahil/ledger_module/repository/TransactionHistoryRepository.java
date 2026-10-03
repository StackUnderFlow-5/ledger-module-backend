package com.sahil.ledger_module.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.sahil.ledger_module.model.TransactionHistory;
import com.sahil.ledger_module.model.TransactionType;

@Repository
public interface TransactionHistoryRepository extends JpaRepository<TransactionHistory, Long> { // TransactionHistory(in <TransactionHistory, Long>) is the entity class (check TransactionHistory.java file, the 4 fields), Long is the type of the primary key (id) of the entity. 
    List<TransactionHistory> findByAccountId(Long accountId);
    List<TransactionHistory> findByAccountIdAndType(Long accountId, TransactionType type);

    Page<TransactionHistory> findByAccountId(Long accountId, Pageable pageable);
}

