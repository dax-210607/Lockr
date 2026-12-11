        # MODULE 1: User & Database Core Foundation

Module 1 establishes the fundamental account and database connectivity layer for the **LOCKR** escrow system. It defines the participant model (`user`), a custom runtime exception for financial operations (`InsufficientFundsException`), database connection management (`DBconnection`), data access logic (`userDAO`), and the relational MySQL `users` table.

---

## Scope 1: `MODEL.user`

### 1. What It Does
The `user` class models a participant (either a Buyer or a Seller) in the LOCKR escrow platform. It encapsulates the user's identity (`userId`), their display name (`name`), and their current account balance (`balance`). It provides financial operations (`deposit` and `withdraw`) with validation to prevent negative balances or invalid operations.

### 2. Overall Code Explanation

#### Imports
- `import EXCEPTIONS.InsufficientFundsException;`  
  **Purpose:** Imported from the `EXCEPTIONS` package to throw when a user attempts to withdraw more funds than their available balance.
- `import java.math.BigDecimal;`  
  **Purpose:** Imported from the standard Java math library to handle financial currency calculations accurately without IEEE 754 floating-point rounding errors.

#### Variables & Fields Defined
- `private int userId`:  
  **Purpose:** Unique integer identifier for the user corresponding to the primary key in the MySQL `users` table.
- `private String name`:  
  **Purpose:** The user's full name or username.
- `private BigDecimal balance`:  
  **Purpose:** The available fiat/currency balance of the user. Initialized to `BigDecimal.ZERO` if null is passed.

#### Constructors & Functions

1. **`public user(int userId, String name, BigDecimal balance)`**
   - **Purpose:** Constructor to initialize a user instance with their ID, name, and initial balance.
   - **Parameters:**
     - `int userId`: Unique ID.
     - `String name`: User name.
     - `BigDecimal balance`: Initial funds (if `null`, defaults safely to `BigDecimal.ZERO`).

2. **`public void deposit(BigDecimal amt)`**
   - **Purpose:** Adds money to the user's available balance.
   - **Validation:** Ensures `amt != null` and `amt > 0`; otherwise throws `IllegalArgumentException`.
   - **Logic:** `this.balance = this.balance.add(amt);`

3. **`public void withdraw(BigDecimal amt)`**
   - **Purpose:** Deducts money from the user's account balance.
   - **Validation:**
     - Checks if `amt == null` or `amt <= 0`; throws `IllegalArgumentException` if true.
     - Checks if `this.balance.compareTo(amt) < 0`; throws `InsufficientFundsException` if the account does not have enough funds.
   - **Logic:** `this.balance = this.balance.subtract(amt);`

4. **`public void Withdraw(BigDecimal amt)`**
   - **Purpose:** Backward-compatibility alias that delegates directly to `withdraw(amt)`.

5. **`public int getUserId()`**
   - **Purpose:** Returns the user's ID integer.

6. **`public String getName()`**
   - **Purpose:** Returns the user's display name String.

7. **`public BigDecimal getBalance()`**
   - **Purpose:** Returns the user's current account balance as a `BigDecimal`.

8. **`public void setBalance(BigDecimal balance)`**
   - **Purpose:** Directly updates the balance field (useful when synchronizing states from the database).

9. **`public String toString()`**
   - **Purpose:** Provides a formatted String representation of the user (`User{id=..., name='...', balance=...}`) for logging and debugging.

---

## Scope 2: `EXCEPTIONS.InsufficientFundsException`

### 1. What It Does
`InsufficientFundsException` is a custom unchecked exception thrown whenever an operation attempts to debit more funds than an account or contract has available. Because it inherits from `RuntimeException`, it does not clutter method signatures while still providing clear failure reasons during transaction processing.

### 2. Overall Code Explanation

#### Imports
- None (inherits from `java.lang.RuntimeException`).

#### Variables & Fields Defined
- Inherits standard exception message and stack trace fields from `RuntimeException`.

#### Functions
1. **`public InsufficientFundsException(String message)`**
   - **Purpose:** Constructs the exception with a detailed error message describing the shortfall (e.g., requested amount vs. available balance).
   - **Parameter:** `String message` passed to `super(message)`.

---

## Scope 3: `db.DBconnection`

### 1. What It Does
`DBconnection` serves as the centralized JDBC connection factory and configuration loader. It manages the database URL, credentials, and provides active MySQL database connections to DAO layers and transaction managers. It supports external configuration via `db.properties` and environment variable overrides, making the project portable across different machines without code recompilation.

### 2. Overall Code Explanation

#### Imports Made & Purpose
- `import java.io.File;`  
  **Purpose:** Used to check for the presence of the external `db.properties` file in the project root directory.
- `import java.io.FileInputStream;`  
  **Purpose:** Opens an input stream to read key-value pairs from `db.properties`.
- `import java.io.IOException;`  
  **Purpose:** Handles possible I/O failures when opening or reading the properties file.
- `import java.sql.Connection;`  
  **Purpose:** Represents an open connection/session with the MySQL database.
- `import java.sql.DriverManager;`  
  **Purpose:** Standard JDBC service that registers database drivers and establishes database connections.
- `import java.sql.SQLException;`  
  **Purpose:** Thrown when a database access error occurs or the connection cannot be established.
- `import java.util.Properties;`  
  **Purpose:** Parses the key-value configuration pairs (`db.url`, `db.user`, `db.password`) from `db.properties`.

#### Variables & Fields Defined
- `private static String url = "jdbc:mysql://localhost:3306/LOCKR";`  
  **Purpose:** The default JDBC connection URL specifying the MySQL protocol, localhost host, port 3306, and database name `LOCKR`. Can be overridden by `db.properties` or environment variable `LOCKR_DB_URL`.
- `private static String user = "root";`  
  **Purpose:** The default database username used to authenticate. Can be overridden by `db.properties` or environment variable `LOCKR_DB_USER`.
- `private static String password = "d210607@M";`  
  **Purpose:** The default database password used for authentication. Can be overridden by `db.properties` or environment variable `LOCKR_DB_PASSWORD`.
- `static { loadProperties(); }`:  
  **Purpose:** Static initializer block executing once when the class is loaded to read configuration overrides before any connection is requested.

#### Functions

1. **`private static void loadProperties()`**
   - **Purpose:** Checks if `db.properties` exists. If present, reads `db.url`, `db.user`, and `db.password`. Then checks for environment variables (`LOCKR_DB_URL`, `LOCKR_DB_USER`, `LOCKR_DB_PASSWORD`), which take top priority.
   - **Parameters:** None.
   - **Return:** `void`.

2. **`public static Connection getConnection() throws SQLException`**
   - **Purpose:** Establishes and returns an active `java.sql.Connection` to the `LOCKR` database using `DriverManager.getConnection(url, user, password)`.
   - **Throws:** `SQLException` if connection fails (e.g., database offline or bad credentials).

3. **`public static Connection getRootConnection() throws SQLException`**
   - **Purpose:** Connects to the MySQL server root host (stripping `/LOCKR` from the URL, e.g. `jdbc:mysql://localhost:3306/`).
   - **Why it is needed:** On a fresh computer where the `LOCKR` database does not exist yet, trying to connect directly to `/LOCKR` throws an `Unknown database 'LOCKR'` error. `getRootConnection()` allows `DatabaseInitializer` to connect and execute `CREATE DATABASE IF NOT EXISTS LOCKR;`.
   - **Return:** `Connection` to the MySQL server root.

4. **`public static String getUrl()`** and **`public static String getUser()`**
   - **Purpose:** Convenience getter methods to inspect the active database URL and username for logging and diagnostics.

---

## Scope 4: `db.userDAO`

### 1. What It Does
`userDAO` (Data Access Object) encapsulates all SQL operations for the `users` table. It supports both standalone queries and transactional queries by offering overloaded methods accepting an external `Connection` parameter.

### 2. Overall Code Explanation

#### Imports
- `import MODEL.user;` — The domain model representing a user.
- `import java.math.BigDecimal;` — For accurate balance values.
- `import java.sql.*;` (`Connection`, `PreparedStatement`, `ResultSet`, `SQLException`) — JDBC interfaces for executing queries safely.
- `import java.util.ArrayList;` and `import java.util.List;` — For returning lists of users.

#### Variables & Fields Defined
- No instance state (stateless DAO pattern).

#### Functions

1. **`public void createUser(user user) throws SQLException`**
   - **Purpose:** Standalone creation; obtains a connection from `DBconnection` and delegates to `createUser(con, user)`.

2. **`public void createUser(Connection con, user user) throws SQLException`**
   - **Purpose:** Inserts a new user record into the MySQL `users` table within a given connection.
   - **Parameters:** `Connection con`, `user user`.
   - **SQL:** `INSERT INTO users (user_id, name, balance) VALUES (?, ?, ?)`
   - **Logic:** Sets parameters `user_id`, `name`, and `balance` in a `PreparedStatement`, then calls `executeUpdate()`.

3. **`public user findById(int userId) throws SQLException`**
   - **Purpose:** Standalone query; opens a connection and calls `findById(con, userId)`.

4. **`public user findById(Connection con, int userId) throws SQLException`**
   - **Purpose:** Retrieves a user by their `user_id` using an existing connection.
   - **Parameters:** `Connection con`, `int userId`.
   - **SQL:** `SELECT user_id, name, balance FROM users WHERE user_id = ?`
   - **Returns:** A populated `user` object if found, or `null` if not found.

5. **`public boolean updateBalance(int userId, BigDecimal newBalance) throws SQLException`**
   - **Purpose:** Standalone balance update; obtains a connection and calls `updateBalance(con, userId, newBalance)`.

6. **`public boolean updateBalance(Connection con, int userId, BigDecimal newBalance) throws SQLException`**
   - **Purpose:** Updates the user's balance column in the database inside a shared transaction.
   - **Parameters:** `Connection con`, `int userId`, `BigDecimal newBalance`.
   - **SQL:** `UPDATE users SET balance = ? WHERE user_id = ?`
   - **Returns:** `true` if rows affected > 0, `false` otherwise.

7. **`public List<user> getAllUsers() throws SQLException`** and **`public List<user> getAllUsers(Connection con) throws SQLException`**
   - **Purpose:** Fetches all users from the `users` table ordered by `user_id ASC` for CLI displays.

---

## Scope 5: MySQL `users` Table

### 1. What It Does
The `users` table persists user accounts, storing their unique primary key identifier, display name, and monetary balance.

### 2. SQL DDL Definition
```sql
CREATE TABLE IF NOT EXISTS users (
    user_id INT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    balance DECIMAL(15, 2) NOT NULL DEFAULT 0.00
);
```

### 3. Column Details
- `user_id` (`INT`, `PRIMARY KEY`): Uniquely identifies each user.
- `name` (`VARCHAR(100)`, `NOT NULL`): The user's name.
- `balance` (`DECIMAL(15, 2)`, `NOT NULL DEFAULT 0.00`): Stores user balance up to 15 digits with 2 decimal places to guarantee financial precision.

---

## Scope 6: `db.DatabaseInitializer` & `db.properties` (Zero-Config Setup)

### 1. What It Does
To ensure anyone running this project on a different computer can execute it without manual SQL setup:
- `db.properties` provides a plain-text configuration file in the project root so other users can adjust credentials without touching Java source code or recompiling.
- `DatabaseInitializer` automatically checks and initializes both the `LOCKR` database and all 4 tables (`users`, `contracts`, `milestones`, `ledger`) upon application boot.

### 2. Overall Code Explanation

#### Imports Made in `DatabaseInitializer.java`
- `import java.sql.Connection;` — Active JDBC database session.
- `import java.sql.SQLException;` — Handles potential database access warnings.
- `import java.sql.Statement;` — Executes DDL statements (`CREATE DATABASE`, `CREATE TABLE`).

#### Functions in `DatabaseInitializer.java`

1. **`public static void initializeDatabase()`**
   - **Purpose:** Automatically bootstraps the database schema on startup.
   - **Step 1:** Obtains a root connection via `DBconnection.getRootConnection()` and runs:
     ```sql
     CREATE DATABASE IF NOT EXISTS LOCKR;
     ```
   - **Step 2:** Obtains a connection to the `LOCKR` database via `DBconnection.getConnection()` and runs DDL statements creating `users`, `contracts`, `milestones`, and `ledger` tables if they do not exist.
   - **Error Handling:** Non-fatal try-catch blocks print clear notices instead of crashing if MySQL is already configured.

#### Configuration via `db.properties`
```properties
db.url=jdbc:mysql://localhost:3306/LOCKR
db.user=root
db.password=d210607@M
```
- Users on other machines can simply open this file, replace `root` or the password with their local credentials, and run the system.


