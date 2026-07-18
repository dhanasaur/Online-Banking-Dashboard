import { useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { accountService, authService } from '../services/api';

/**
 * Create Account Form — FR1, FR9.
 * Collects account number, holder name, type, and initial balance.
 */
function CreateAccountForm() {
  const navigate = useNavigate();
  const [formData, setFormData] = useState({
    userId: '',
    accountNumber: '',
    accountHolderName: '',
    accountType: 'Savings'
  });
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData(prev => ({
      ...prev,
      [name]: name === 'userId' ? value : value
    }));
  };

  const isAdmin = authService.isAdmin();

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError(null);

    const payload = {
      accountNumber: formData.accountNumber,
      accountHolderName: formData.accountHolderName,
      accountType: formData.accountType
    };
    if (isAdmin) {
      payload.userId = parseInt(formData.userId);
    }

    try {
      const response = await accountService.createAccount(payload);
      navigate(`/accounts/${response.data.accountId}`);
    } catch (err) {
      if (err.response && err.response.data) {
        if (err.response.data.status === 409) {
          setError(
            <span>
              {err.response.data.message || 'Account limit reached.'}{' '}
              <Link to="/requests" style={{ color: 'inherit', textDecoration: 'underline', fontWeight: 'bold' }}>
                Go to requests page to submit a limit overage request
              </Link>
            </span>
          );
        } else if (err.response.data.messages) {
          setError(Object.values(err.response.data.messages).join(', '));
        } else {
          setError(err.response.data.message || 'Validation failed');
        }
      } else {
        setError('An unexpected error occurred. Please try again.');
      }
    } finally {
      setLoading(false);
    }
  };

  return (
    <div>
      <Link to="/" className="back-link">← Back to accounts</Link>

      <div className="card" style={{ maxWidth: 520, margin: '0 auto' }}>
        <div className="page-header">
          <h1>{isAdmin ? 'Open New Account (Admin Only)' : 'Open New Account'}</h1>
          <p>{isAdmin ? 'Create a savings or checking account for a customer.' : 'Open a savings or checking account.'}</p>
        </div>

        {error && <div className="alert alert-error">{error}</div>}

        <form onSubmit={handleSubmit}>
          {isAdmin && (
            <div className="form-group">
              <label htmlFor="create-userId">User ID (Owner of the account)</label>
              <input
                type="number"
                id="create-userId"
                name="userId"
                value={formData.userId}
                onChange={handleChange}
                required
                placeholder="e.g. 2"
              />
            </div>
          )}

          <div className="form-group">
            <label htmlFor="create-accountHolderName">Account Holder Name</label>
            <input
              type="text"
              id="create-accountHolderName"
              name="accountHolderName"
              value={formData.accountHolderName}
              onChange={handleChange}
              required
              placeholder="e.g. John Doe"
            />
          </div>

          <div className="form-group">
            <label htmlFor="create-accountNumber">Account Number (10 digits)</label>
            <input
              type="text"
              id="create-accountNumber"
              name="accountNumber"
              value={formData.accountNumber}
              onChange={handleChange}
              required
              pattern="\d{10}"
              title="Must be exactly 10 digits"
              placeholder="e.g. 1234567890"
            />
          </div>

          <div className="form-group">
            <label htmlFor="create-accountType">Account Type</label>
            <select
              id="create-accountType"
              name="accountType"
              value={formData.accountType}
              onChange={handleChange}
            >
              <option value="Savings">Savings</option>
              <option value="Checking">Checking</option>
            </select>
          </div>

          <div className="form-group">
            <label>Starting Balance</label>
            <input
              type="text"
              value="$500.00"
              disabled
              style={{ backgroundColor: 'var(--color-bg-secondary)', cursor: 'not-allowed' }}
            />
            <small className="text-secondary" style={{ marginTop: '4px', display: 'block' }}>
              Note: The starting balance is fixed server-side at $500.00.
            </small>
          </div>

          <button type="submit" className="btn btn-primary btn-full mt-2" disabled={loading}>
            {loading ? (
              <span className="spinner" style={{ width: 14, height: 14, borderWidth: 2 }}></span>
            ) : 'Open Account'}
          </button>
        </form>
      </div>
    </div>
  );
}

export default CreateAccountForm;
