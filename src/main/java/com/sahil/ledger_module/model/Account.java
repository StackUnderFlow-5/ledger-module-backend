package com.sahil.ledger_module.model;

import java.math.BigDecimal;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Account {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    private String accountName;
    private BigDecimal balance;
}

// .getBalance() and .setBalance() A standard Lombok-generated or manually written mutator (setter) method coming from your Account entity model class (Account.java).

// Example: When you define private BigDecimal balance; inside your Account model, Lombok's @Data or @Getter/@Setter annotations automatically generate getBalance() and setBalance(BigDecimal balance) methods for every account object instance.

// used in LedgerService.java