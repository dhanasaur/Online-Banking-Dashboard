import { useState } from 'react';
import { transactionService } from '../services/api';

/**
 * Withdraw Form — FR5, FR9.
 * Initiates a withdrawal from the account.
 */
function WithdrawForm({ accountNumber, onComplete }) {
  const [amount, setAmount] = useState('');
  const [description, setDescription] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  const [success, setSuccess] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    setSuccess(false);

    try {
      await transactionService.withdraw({
        accountNumber,
        amount: parseFloat(amount),
        description
      });
      setSuccess(true);
      setAmount('');
      setDescription('');
      onComplete(); // Refresh parent details
    } catch (err) {
      setError(err.response?.data?.message || 'Withdrawal failed');
    } finally {
      setLoading(false);
    }
  };

  return (
    <form onSubmit={handleSubmit} className="mt-2">
      {error && <div className="alert alert-error">{error}</div>}
      {success && <div className="alert alert-success">Withdrawal successful!</div>}

      <div className="form-group">
        <label htmlFor="withdraw-amount">Amount ($)</label>
        <input
          type="number"
          id="withdraw-amount"
          value={amount}
          onChange={(e) => setAmount(e.target.value)}
          min="0.01"
          step="0.01"
          required
          placeholder="0.00"
        />
      </div>

      <div className="form-group">
        <label htmlFor="withdraw-desc">Description (Optional)</label>
        <input
          type="text"
          id="withdraw-desc"
          value={description}
          onChange={(e) => setDescription(e.target.value)}
          placeholder="e.g. ATM withdrawal"
        />
      </div>

      <button type="submit" className="btn btn-danger btn-full mt-2" disabled={loading}>
        {loading ? (
          <span className="spinner" style={{ width: 14, height: 14, borderWidth: 2 }}></span>
        ) : 'Withdraw Funds'}
      </button>
    </form>
  );
}

export default WithdrawForm;
