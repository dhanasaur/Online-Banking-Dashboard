import { useState, useEffect } from 'react';
import { transactionService, accountService } from '../services/api';

/**
 * Transfer Form — FR6, FR9.
 * Initiates an atomic transfer between two accounts.
 */
function TransferForm({ accountNumber, onComplete }) {
  const [recipientAccountNumber, setRecipientAccountNumber] = useState('');
  const [isManual, setIsManual] = useState(false);
  const [amount, setAmount] = useState('');
  const [description, setDescription] = useState('');
  const [accounts, setAccounts] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  const [success, setSuccess] = useState(false);

  useEffect(() => {
    // Load accounts to populate dropdown
    accountService.getAllAccounts()
      .then(res => {
        // Filter out current account
        const filtered = res.data.filter(a => a.accountNumber !== accountNumber);
        setAccounts(filtered);
        if (filtered.length === 0) {
          setIsManual(true);
        }
      })
      .catch(console.error);
  }, [accountNumber]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    setSuccess(false);

    try {
      await transactionService.transfer({
        senderAccountNumber: accountNumber,
        recipientAccountNumber,
        amount: parseFloat(amount),
        description
      });
      setSuccess(true);
      setAmount('');
      setDescription('');
      setRecipientAccountNumber('');
      onComplete(); // Refresh parent details
    } catch (err) {
      setError(err.response?.data?.message || 'Transfer failed');
    } finally {
      setLoading(false);
    }
  };

  return (
    <form onSubmit={handleSubmit} className="mt-2">
      {error && <div className="alert alert-error">{error}</div>}
      {success && <div className="alert alert-success">Transfer successful!</div>}

      <div className="form-group">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '6px' }}>
          <label htmlFor="transfer-to" style={{ margin: 0 }}>Destination Account</label>
          {accounts.length > 0 && (
            <button
              type="button"
              className="btn-link text-xs"
              onClick={() => {
                setIsManual(!isManual);
                setRecipientAccountNumber('');
              }}
            >
              {isManual ? 'Select from my accounts' : 'Enter account number manually'}
            </button>
          )}
        </div>

        {isManual ? (
          <input
            type="text"
            id="transfer-to"
            value={recipientAccountNumber}
            onChange={(e) => setRecipientAccountNumber(e.target.value)}
            placeholder="Enter 10-digit account number"
            pattern="\d{10}"
            title="Must be exactly 10 digits"
            required
          />
        ) : (
          <select
            id="transfer-to"
            value={recipientAccountNumber}
            onChange={(e) => setRecipientAccountNumber(e.target.value)}
            required
          >
            <option value="">Select an account</option>
            {accounts.map(acc => (
              <option key={acc.accountId} value={acc.accountNumber}>
                {acc.accountHolderName} (•••• {acc.accountNumber.slice(-4)})
              </option>
            ))}
          </select>
        )}
      </div>

      <div className="form-group">
        <label htmlFor="transfer-amount">Amount ($)</label>
        <input
          type="number"
          id="transfer-amount"
          value={amount}
          onChange={(e) => setAmount(e.target.value)}
          min="0.01"
          step="0.01"
          required
          placeholder="0.00"
        />
      </div>

      <div className="form-group">
        <label htmlFor="transfer-desc">Description (Optional)</label>
        <input
          type="text"
          id="transfer-desc"
          value={description}
          onChange={(e) => setDescription(e.target.value)}
          placeholder="e.g. Rent payment"
        />
      </div>

      <button type="submit" className="btn btn-primary btn-full mt-2" disabled={loading}>
        {loading ? (
          <span className="spinner" style={{ width: 14, height: 14, borderWidth: 2 }}></span>
        ) : 'Transfer Funds'}
      </button>
    </form>
  );
}

export default TransferForm;
