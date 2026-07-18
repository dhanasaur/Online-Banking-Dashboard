import { useState, useEffect } from 'react';
import { useLocation, Link } from 'react-router-dom';
import { accountService } from '../services/api';
import DepositForm from './DepositForm';
import WithdrawForm from './WithdrawForm';
import TransferForm from './TransferForm';
import TransactionHistory from './TransactionHistory';

/**
 * Account Details — FR3.
 * Shows account info, transaction actions (tabbed), and transaction history.
 */
function AccountDetails() {
  const query = new URLSearchParams(useLocation().search);
  const accountNumber = query.get('number');
  const [account, setAccount] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [activeTab, setActiveTab] = useState('deposit');
  const [refreshTrigger, setRefreshTrigger] = useState(0);

  const fetchAccount = async () => {
    try {
      const response = await accountService.getAccountById(accountNumber);
      setAccount(response.data);
    } catch (err) {
      setError('Failed to fetch account details.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (accountNumber) {
      fetchAccount();
    } else {
      setError('No account specified.');
      setLoading(false);
    }
  }, [accountNumber, refreshTrigger]);

  const handleTransactionComplete = () => {
    setRefreshTrigger(prev => prev + 1);
  };

  if (loading) return <div className="spinner-center"><div className="spinner"></div></div>;
  if (error) return <div className="alert alert-error">{error}</div>;
  if (!account) return <div className="alert alert-error">Account not found</div>;

  return (
    <div>
      <Link to="/" className="back-link">← Back to accounts</Link>

      {/* Account Info */}
      <div className="account-info-card">
        <div className="account-info-header">
          <div className="account-info-left">
            <span className="label">{account.accountType} Account</span>
            <h2>{account.accountHolderName}</h2>
            <div className="text-xs text-tertiary mt-1" style={{ fontSize: '13px', opacity: 0.8 }}>
              Account ID: <span className="text-mono">#{account.accountId}</span>
            </div>
          </div>
          <div className="account-info-right">
            <span className="label">Account Number</span>
            <div className="text-mono">{account.accountNumber}</div>
          </div>
        </div>
        <div>
          <span className="label">Available Balance</span>
          <div className="balance-display">
            ${account.balance.toLocaleString('en-US', { minimumFractionDigits: 2 })}
          </div>
        </div>
      </div>

      {account.status === 'CLOSED' && (
        <div className="alert alert-error mb-4" style={{
          backgroundColor: 'rgba(244, 67, 54, 0.1)',
          border: '1px solid rgba(244, 67, 54, 0.3)',
          color: '#f44336',
          padding: '12px 16px',
          borderRadius: '8px',
          fontSize: '14px',
          fontWeight: '500',
          display: 'flex',
          alignItems: 'center',
          gap: '8px'
        }}>
          ⚠️ This account was closed on {account.closedAt ? new Date(account.closedAt).toLocaleString() : 'an unknown date'}. No further transactions can be processed.
        </div>
      )}

      <div className="detail-layout">
        {/* Left — Transaction History */}
        <div>
          <h2 className="mb-4">Transaction History</h2>
          <div className="card-flat">
            <TransactionHistory accountNumber={account.accountNumber} refreshTrigger={refreshTrigger} />
          </div>
        </div>

        {/* Right — Action Panel */}
        <div className="card">
          <h3 className="mb-2">Quick Actions</h3>

          {account.status === 'CLOSED' ? (
            <div className="text-secondary" style={{ padding: '16px 0', fontSize: '13px', textAlign: 'center' }}>
              Actions are unavailable because this account is closed.
            </div>
          ) : (
            <>
              <div className="tabs">
                <button
                  className={`tab ${activeTab === 'deposit' ? 'active' : ''}`}
                  onClick={() => setActiveTab('deposit')}
                >
                  Deposit
                </button>
                <button
                  className={`tab ${activeTab === 'withdraw' ? 'active' : ''}`}
                  onClick={() => setActiveTab('withdraw')}
                >
                  Withdraw
                </button>
                <button
                  className={`tab ${activeTab === 'transfer' ? 'active' : ''}`}
                  onClick={() => setActiveTab('transfer')}
                >
                  Transfer
                </button>
              </div>

              {activeTab === 'deposit' && <DepositForm accountNumber={account.accountNumber} onComplete={handleTransactionComplete} />}
              {activeTab === 'withdraw' && <WithdrawForm accountNumber={account.accountNumber} onComplete={handleTransactionComplete} />}
              {activeTab === 'transfer' && <TransferForm accountNumber={account.accountNumber} onComplete={handleTransactionComplete} />}
            </>
          )}
        </div>
      </div>
    </div>
  );
}

export default AccountDetails;
