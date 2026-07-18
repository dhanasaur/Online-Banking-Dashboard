import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { accountService, authService } from '../services/api';

/**
 * Account Dashboard — FR2, FR8.
 * Displays all accounts in a clean card grid.
 */
function AccountDashboard() {
  const [accounts, setAccounts] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const isAdmin = authService.isAdmin();

  const fetchAccounts = async () => {
    try {
      const response = await accountService.getAllAccounts();
      setAccounts(response.data);
    } catch (err) {
      setError('Failed to fetch accounts. Please ensure the server is running.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchAccounts();
  }, []);

  const handleDelete = async (e, accountNumber) => {
    e.preventDefault();
    e.stopPropagation();
    if (window.confirm('Are you sure you want to close this account?')) {
      try {
        await accountService.deleteAccount(accountNumber);
        fetchAccounts();
      } catch (err) {
        alert(err.response?.data?.message || 'Failed to close account');
      }
    }
  };

  if (loading) {
    return <div className="spinner-center"><div className="spinner"></div></div>;
  }

  if (error) {
    return <div className="alert alert-error">{error}</div>;
  }

  return (
    <div>
      <div className="page-header" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
        <div>
          <h1>Accounts</h1>
          <p>{isAdmin ? 'System administration view of all accounts.' : 'Manage your bank accounts and view balances.'}</p>
        </div>
        {isAdmin ? (
          <Link to="/accounts/new" className="btn btn-primary">
            + Create Account
          </Link>
        ) : (
          <div style={{ display: 'flex', gap: '8px' }}>
            <Link to="/requests" className="btn btn-ghost">
              Overage Requests
            </Link>
            <Link to="/accounts/new" className="btn btn-primary">
              + Open Account
            </Link>
          </div>
        )}
      </div>

      {accounts.length === 0 ? (
        <div className="card">
            <div className="empty-state">
              <h3>No accounts yet</h3>
              <p>{isAdmin ? 'Create an account for a customer to get started.' : 'Open your first account to get started.'}</p>
              <Link to="/accounts/new" className="btn btn-primary">
                + Create Account
              </Link>
            </div>
        </div>
      ) : (
        <div className="dashboard-grid">
          {accounts.map(account => (
            <Link
              key={account.accountId}
              to={`/account?number=${account.accountNumber}`}
              style={{ textDecoration: 'none', color: 'inherit' }}
            >
              <div className="account-card" style={{ position: 'relative', opacity: account.status === 'CLOSED' ? 0.7 : 1 }}>
                <div className="account-card-header">
                   <span className="account-type-badge">{account.accountType}</span>
                  {account.status === 'CLOSED' ? (
                    <span style={{
                      backgroundColor: 'rgba(244, 67, 54, 0.15)',
                      color: '#f44336',
                      border: '1px solid rgba(244, 67, 54, 0.3)',
                      padding: '2px 8px',
                      borderRadius: '12px',
                      fontSize: '10px',
                      fontWeight: '600'
                    }}>CLOSED</span>
                  ) : (
                    <span className="account-number">•••• {account.accountNumber.slice(-4)}</span>
                  )}
                </div>
                <div className="account-card-body">
                  <div className="account-holder-name">{account.accountHolderName}</div>
                  
                  <div className="text-xs text-tertiary mt-1">
                    Account Number: <span className="text-mono">{account.accountNumber}</span>
                  </div>
                  {isAdmin && account.userId && (
                    <div className="text-xs text-tertiary mt-1">
                      User ID: <span className="text-mono">#{account.userId}</span>
                    </div>
                  )}

                  <div className="label mt-2">Balance</div>
                  <div className="account-balance">
                    ${account.balance.toLocaleString('en-US', { minimumFractionDigits: 2 })}
                  </div>

                  {account.status !== 'CLOSED' && (
                    <button
                      className="btn btn-ghost btn-sm text-danger"
                      onClick={(e) => handleDelete(e, account.accountNumber)}
                      style={{
                        position: 'absolute',
                        bottom: '16px',
                        right: '16px',
                        padding: '4px 8px',
                        height: 'auto'
                      }}
                    >
                      Close
                    </button>
                  )}
                </div>
              </div>
            </Link>
          ))}
        </div>
      )}
    </div>
  );
}

export default AccountDashboard;
