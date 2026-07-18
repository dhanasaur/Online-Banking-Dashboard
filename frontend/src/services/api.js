import axios from 'axios';

const API_BASE_URL = 'http://localhost:8080/api';

const apiClient = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json',
  },
});

// Attach JWT token to every request
apiClient.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('token');
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

// Handle 401 responses — redirect to login
apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response && error.response.status === 401) {
      localStorage.removeItem('token');
      localStorage.removeItem('username');
      window.location.href = '/login';
    }
    return Promise.reject(error);
  }
);

export const authService = {
  register: (data) => apiClient.post('/auth/register', data),
  login: (data) => apiClient.post('/auth/login', data),
  logout: () => {
    localStorage.removeItem('token');
    localStorage.removeItem('username');
    localStorage.removeItem('role');
    localStorage.removeItem('userId');
  },
  isAuthenticated: () => !!localStorage.getItem('token'),
  getUsername: () => localStorage.getItem('username'),
  getRole: () => localStorage.getItem('role'),
  getUserId: () => localStorage.getItem('userId'),
  isAdmin: () => localStorage.getItem('role') === 'SYSTEM_ADMIN',
};

export const accountService = {
  createAccount: (accountData) => apiClient.post('/accounts', accountData),
  getAllAccounts: () => apiClient.get('/accounts/me'),
  getAccountById: (accountNumber) => apiClient.get(`/accounts/me/${accountNumber}`),
  deleteAccount: (accountNumber) => apiClient.delete(`/accounts/me/${accountNumber}`),
  getAccountAudit: (accountNumber, params) => apiClient.get('/transactions/me', { params: { ...params, accountNumber } }),
  getAggregateAudit: (params) => apiClient.get('/transactions/me', { params }),
};

export const transactionService = {
  deposit: (data) => apiClient.post('/transactions/deposit', data),
  withdraw: (data) => apiClient.post('/transactions/withdraw', data),
  transfer: (data) => apiClient.post('/transactions/transfer', data),
  getTransactions: (accountNumber) => apiClient.get('/transactions/me', { params: { accountNumber } }),
  getAllTransactions: (params) => apiClient.get('/admin/transactions', { params }),
};

export const accountRequestService = {
  submitRequest: (data) => apiClient.post('/account-requests', data),
  getRequests: (params) => apiClient.get('/account-requests', { params }),
  getRequestById: (id) => apiClient.get(`/account-requests/${id}`),
  reviewRequest: (id, data) => apiClient.patch(`/account-requests/${id}`, data),
};

export default apiClient;
