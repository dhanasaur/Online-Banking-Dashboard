# Online Banking Dashboard — Setup & Architecture Guide

Welcome to your Online Banking Dashboard! This guide explains how to start the application, the required startup order, and how the frontend and backend communicate.

## 1. How to Run the Application

To run the full stack, you need to start the Backend first, and then the Frontend. 

### Step 1: Start the Backend (Spring Boot)
The backend must be started first because it hosts the REST API that the frontend needs to fetch data and process transactions. It will also automatically create the necessary database tables on startup.

1. Open a terminal.
2. Navigate to the backend directory:
   ```bash
   cd c:\Users\DHANA SUNDAR\Desktop\ADP\onlinebankingdashboard\backend
   ```
3. Run the Spring Boot application:
   ```bash
   mvn spring-boot:run
   ```
*The backend will start and listen for requests on **http://localhost:8080**.*

### Step 2: Start the Frontend (React + Vite)
Once the backend is running, you can start the frontend interface.

1. Open a **new** (second) terminal window.
2. Navigate to the frontend directory:
   ```bash
   cd c:\Users\DHANA SUNDAR\Desktop\ADP\onlinebankingdashboard\frontend
   ```
3. Run the Vite development server:
   ```bash
   npm run dev
   ```
*The frontend will start and be accessible in your web browser at **http://localhost:5173**.*

---

## 2. Architecture & Connectivity Explained

This application follows a classic decoupled client-server architecture:

### The Backend (Server)
- **Role:** Handles business logic, validates data, and interacts with the MySQL Database.
- **Tech Stack:** Spring Boot (Java).
- **Location:** Runs on port `8080`.
- **Database Connection:** Connects to MySQL (`online_banking_db`) via Spring Data JPA. It uses the credentials (`root`/`lambda`) defined in `application.properties`.
- **CORS:** To allow the frontend (running on port `5173`) to communicate with the backend (running on port `8080`), the backend implements a **CORS (Cross-Origin Resource Sharing)** configuration in `CorsConfig.java`. This explicitly permits the frontend to make requests without the browser blocking them for security reasons.

### The Frontend (Client)
- **Role:** Renders the user interface, collects user input, and displays data.
- **Tech Stack:** React (built with Vite).
- **Location:** Runs on port `5173`.
- **API Connectivity:** 
  - All communication happens via HTTP requests (using the `axios` library).
  - Inside `frontend/src/services/api.js`, there is a centralized `apiClient` configured to point to the backend's base URL: `http://localhost:8080/api`.
  - When you perform an action (e.g., clicking "Deposit"), the React component calls a function in `api.js` (like `transactionService.deposit()`), which sends a `POST` request to the Spring Boot backend (`http://localhost:8080/api/transactions/deposit`).

### The Flow of Data
Here is exactly what happens when you make a transfer:
1. **User Action:** You fill out the Transfer form on the React UI and click "Submit".
2. **Frontend Request:** React uses Axios to send a JSON payload (containing account IDs and amount) as an HTTP POST request to the backend at `http://localhost:8080/api/transactions/transfer`.
3. **Backend Processing:** 
   - The Spring Boot `TransactionController` receives the request.
   - The `TransactionService` validates the data (e.g., checks for sufficient funds).
   - The service uses `@Transactional` to update the MySQL database atomically (debiting one account and crediting another).
4. **Backend Response:** Spring Boot sends back an HTTP 200 OK response with the updated account data.
5. **Frontend Update:** React receives the success response and triggers a re-render to update the balances displayed on your screen instantly.
