package com.sahil.ledger_module.model;

import java.math.BigDecimal;

import jakarta.persistence.Column;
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
    
    @Column(nullable = false, unique = true)    // Ensure account names are unique. if 2 people create same account name at same time, this will avoid them to do and prevent race condition. "No. Banks use generated account numbers as the identifier. Names are just labels. I used names as the key to keep the project simple, and I know that's a limitation.
    private String accountName;
    
    private BigDecimal balance;
}

// .getBalance() and .setBalance() A standard Lombok-generated or manually written mutator (setter) method coming from your Account entity model class (Account.java).

// Example: When you define private BigDecimal balance; inside your Account model, Lombok's @Data or @Getter/@Setter annotations automatically generate getBalance() and setBalance(BigDecimal balance) methods for every account object instance.

// used in LedgerService.java