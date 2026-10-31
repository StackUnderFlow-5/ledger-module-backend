```mermaid
flowchart TD
    A["1. LedgerModuleApplication.java<br/>Application entry point"]
    A --> B["2. Spring Boot Startup<br/>Bean creation and configuration"]
    B --> C["3. Client / Swagger UI<br/>Sends HTTP request"]
    C --> D["4. LedgerController.java<br/>Receives API request"]

    D --> E{"Request Type"}

    E -->|Money Transfer| F["5. LedgerService.java<br/>transferMoney()"]
    E -->|Create / Fetch Account| F
    E -->|Transaction History| F
    E -->|Double-Entry Validation| G["6. ValidationService.java<br/>validateTransaction()"]

    F --> H["7. AccountRepository.java<br/>Fetch accounts / acquire locks"]
    F --> I["8. TransactionHistoryRepository.java<br/>Save and retrieve history"]

    H --> J["9. Account.java<br/>Account Entity"]
    I --> K["10. TransactionHistory.java<br/>Transaction History Entity"]

    J --> L[("11. PostgreSQL Database<br/>account table")]
    K --> M[("11. PostgreSQL Database<br/>transaction_history table")]

    L --> N["12. DTO Mapping<br/>AccountResponse / TransactionHistoryResponse"]
    M --> N

    G --> H

    N --> O["13. LedgerController.java<br/>Build HTTP Response"]
    O --> P["Client receives response"]

    F -. Business exceptions .-> Q["14. GlobalExceptionHandler.java"]
    G -. Validation exceptions .-> Q

    Q --> R["ErrorResponse.java"]
    R --> P
```
