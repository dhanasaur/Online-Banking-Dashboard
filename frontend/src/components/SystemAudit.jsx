import { useState, useEffect } from 'react';
import { transactionService } from '../services/api';

/**
 * System Audit Component — Admin Only.
 * Displays a paginated list of all transactions system-wide with dynamic filters.
 */
function SystemAudit() {
  const [transactions, setTransactions] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  // Filters State
  const [userId, setUserId] = useState('');
  const [accountId, setAccountId] = useState('');
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');
  const [transactionType, setTransactionType] = useState('');
  
  // Pagination State
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const size = 15;

  const fetchTransactions = async () => {
    setLoading(true);
    setError(null);
    try {
      const params = {
        page,
        size,
        userId: userId ? parseInt(userId) : undefined,
        accountId: accountId ? parseInt(accountId) : undefined,
        startDate: startDate ? new Date(startDate).toISOString() : undefined,
        endDate: endDate ? new Date(endDate).toISOString() : undefined,
        transactionType: transactionType || undefined
      };

      const response = await transactionService.getAllTransactions(params);
      setTransactions(response.data.content || []);
      setTotalPages(response.data.totalPages || 0);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to fetch audit log.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchTransactions();
  }, [page]);

  const handleFilterSubmit = (e) => {
    e.preventDefault();
    setPage(0); // Reset page on filter submit
    fetchTransactions();
  };

  const handleClearFilters = () => {
    setUserId('');
    setAccountId('');
    setStartDate('');
    setEndDate('');
    setTransactionType('');
    setPage(0);
  };

  return (
    <div>
      <div className="page-header">
        <h1>System Audit Trail</h1>
        <p>Monitor all financial activities and transactions system-wide.</p>
      </div>

      {/* Filter Card */}
      <div className="card mb-4">
        <h3 className="mb-4">Filters</h3>
        <form onSubmit={handleFilterSubmit}>
          <div className="grid-3" style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))', gap: '16px' }}>
            <div className="form-group mb-0">
              <label htmlFor="filter-userId">Filter by User ID</label>
              <input
                type="number"
                id="filter-userId"
                value={userId}
                onChange={(e) => setUserId(e.target.value)}
                placeholder="User ID"
              />
            </div>

            <div className="form-group mb-0">
              <label htmlFor="filter-accountId">Filter by Account ID</label>
              <input
                type="number"
                id="filter-accountId"
                value={accountId}
                onChange={(e) => setAccountId(e.target.value)}
                placeholder="Account ID"
              />
            </div>

            <div className="form-group mb-0">
              <label htmlFor="filter-type">Transaction Type</label>
              <select
                id="filter-type"
                value={transactionType}
                onChange={(e) => setTransactionType(e.target.value)}
              >
                <option value="">All Types</option>
                <option value="DEPOSIT">DEPOSIT</option>
                <option value="WITHDRAWAL">WITHDRAWAL</option>
                <option value="TRANSFER_OUT">TRANSFER_OUT</option>
                <option value="TRANSFER_IN">TRANSFER_IN</option>
              </select>
            </div>

            <div className="form-group mb-0">
              <label htmlFor="filter-startDate">Start Date</label>
              <input
                type="datetime-local"
                id="filter-startDate"
                value={startDate}
                onChange={(e) => setStartDate(e.target.value)}
              />
            </div>

            <div className="form-group mb-0">
              <label htmlFor="filter-endDate">End Date</label>
              <input
                type="datetime-local"
                id="filter-endDate"
                value={endDate}
                onChange={(e) => setEndDate(e.target.value)}
              />
            </div>

            <div className="form-group mb-0" style={{ display: 'flex', alignItems: 'flex-end', gap: '8px' }}>
              <button type="submit" className="btn btn-primary" style={{ flex: 1, height: '40px' }}>
                Search
              </button>
              <button
                type="button"
                className="btn btn-ghost"
                onClick={handleClearFilters}
                style={{ flex: 1, height: '40px' }}
              >
                Clear
              </button>
            </div>
          </div>
        </form>
      </div>

      {error && <div className="alert alert-error mb-4">{error}</div>}

      {/* Audit Log Table */}
      <div className="card-flat">
        {loading ? (
          <div className="spinner-center"><div className="spinner"></div></div>
        ) : transactions.length === 0 ? (
          <div className="empty-state">No matching transactions found in the audit logs.</div>
        ) : (
          <>
            <div className="table-container">
              <table>
                <thead>
                  <tr>
                    <th>Tx ID</th>
                    <th>Date</th>
                    <th>Account ID</th>
                    <th>Type</th>
                    <th>Description</th>
                    <th>Recipient ID</th>
                    <th>Amount</th>
                  </tr>
                </thead>
                <tbody>
                  {transactions.map(txn => {
                    const date = new Date(txn.transactionDate).toLocaleString();
                    let amountClass = 'text-success';
                    let amountPrefix = '+';

                    if (txn.transactionType === 'WITHDRAWAL' || txn.transactionType === 'TRANSFER_OUT') {
                      amountClass = 'text-danger';
                      amountPrefix = '-';
                    }

                    const badgeClass = `txn-badge ${txn.transactionType.toLowerCase()}`;

                    return (
                      <tr key={txn.transactionId}>
                        <td className="text-mono text-tertiary">#{txn.transactionId}</td>
                        <td>{date}</td>
                        <td className="text-mono">Account #{txn.accountId}</td>
                        <td>
                          <span className={badgeClass}>
                            {txn.transactionType}
                          </span>
                        </td>
                        <td>{txn.description || '—'}</td>
                        <td className="text-mono">
                          {txn.recipientAccountId ? `#${txn.recipientAccountId}` : '—'}
                        </td>
                        <td className={amountClass} style={{ fontWeight: '600' }}>
                          {amountPrefix}${txn.amount.toLocaleString('en-US', { minimumFractionDigits: 2 })}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>

            {/* Pagination Controls */}
            {totalPages > 1 && (
              <div className="pagination" style={{ display: 'flex', justifyContent: 'center', alignItems: 'center', gap: '16px', marginTop: '24px' }}>
                <button
                  className="btn btn-ghost btn-sm"
                  disabled={page === 0}
                  onClick={() => setPage(prev => Math.max(0, prev - 1))}
                >
                  ← Previous
                </button>
                <span className="text-secondary" style={{ fontSize: '13px' }}>
                  Page {page + 1} of {totalPages}
                </span>
                <button
                  className="btn btn-ghost btn-sm"
                  disabled={page >= totalPages - 1}
                  onClick={() => setPage(prev => Math.min(totalPages - 1, prev + 1))}
                >
                  Next →
                </button>
              </div>
            )}
          </>
        )}
      </div>
    </div>
  );
}

export default SystemAudit;
