import { useState, useEffect } from 'react';
import { transactionService } from '../services/api';

/**
 * Transaction History — FR7.
 * Displays a clean table of all transactions for the account.
 */

function TransactionHistory({ accountNumber, refreshTrigger }) {
  const [transactions, setTransactions] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  useEffect(() => {
    const fetchTransactions = async () => {
      setLoading(true);
      try {
        const response = await transactionService.getTransactions(accountNumber);
        setTransactions(response.data);
      } catch (err) {
        setError('Failed to load transaction history.');
      } finally {
        setLoading(false);
      }
    };

    if (accountNumber) {
      fetchTransactions();
    }
  }, [accountNumber, refreshTrigger]);

  if (loading) return <div className="spinner-center"><div className="spinner"></div></div>;
  if (error) return <div className="alert alert-error">{error}</div>;

  if (transactions.length === 0) {
    return <div className="empty-state">No transactions found for this account.</div>;
  }

  return (
    <div className="table-container">
      <table>
        <thead>
          <tr>
            <th>ID</th>
            <th>Date</th>
            <th>Type</th>
            <th>Description</th>
            <th>Recipient ID</th>
            <th>Amount</th>
            <th>Balance After</th>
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
                <td className="text-mono" style={{ fontWeight: '500' }}>
                  {txn.balanceAfter != null ? `$${txn.balanceAfter.toLocaleString('en-US', { minimumFractionDigits: 2 })}` : '—'}
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}

export default TransactionHistory;
