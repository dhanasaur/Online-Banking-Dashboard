import { useState } from 'react';
import { BrowserRouter as Router, Routes, Route, Link, Navigate, useNavigate } from 'react-router-dom';
import AccountDashboard from './components/AccountDashboard';
import AccountDetails from './components/AccountDetails';
import CreateAccountForm from './components/CreateAccountForm';
import SystemAudit from './components/SystemAudit';
import CustomerAudit from './components/CustomerAudit';
import CustomerRequests from './components/CustomerRequests';
import AdminRequests from './components/AdminRequests';
import LoginPage from './components/LoginPage';
import { authService } from './services/api';
import './index.css';

function AppContent() {
  const [user, setUser] = useState(authService.getUsername());
  const [role, setRole] = useState(authService.getRole());
  const navigate = useNavigate();

  const handleLogin = (username, userRole) => {
    setUser(username);
    setRole(userRole);
  };

  const handleLogout = () => {
    authService.logout();
    setUser(null);
    setRole(null);
    navigate('/login');
  };

  const isAdmin = role === 'SYSTEM_ADMIN';

  if (!user) {
    return (
      <Routes>
        <Route path="/login" element={<LoginPage onLogin={handleLogin} />} />
        <Route path="*" element={<Navigate to="/login" replace />} />
      </Routes>
    );
  }

  return (
    <div className="app-layout">
      <header className="header">
        <div className="header-inner">
          <Link to="/" className="logo">
            <span className="logo-mark">N</span>
            Nexus Banking
          </Link>
          <div className="header-actions">
            {isAdmin ? (
              <>
                <Link to="/audit" className="btn btn-ghost btn-sm">
                  System Audit
                </Link>
                <Link to="/requests" className="btn btn-ghost btn-sm">
                  Requests
                </Link>
                <Link to="/accounts/new" className="btn btn-primary btn-sm">
                  + Create Account
                </Link>
              </>
            ) : (
              <>
                <Link to="/requests" className="btn btn-ghost btn-sm">
                  My Requests
                </Link>
                <Link to="/accounts/new" className="btn btn-primary btn-sm">
                  + Open Account
                </Link>
              </>
            )}
            <span className="header-user">
              {user} {role && <span style={{ fontSize: '11px', opacity: 0.6 }}>({role})</span>}
            </span>
            <button onClick={handleLogout} className="btn btn-ghost btn-sm">
              Sign out
            </button>
          </div>
        </div>
      </header>

      <main>
        <div className="container">
          <Routes>
            <Route path="/" element={<AccountDashboard />} />
            <Route path="/accounts/new" element={<CreateAccountForm />} />
            <Route path="/audit" element={isAdmin ? <SystemAudit /> : <CustomerAudit />} />
            <Route path="/requests" element={isAdmin ? <AdminRequests /> : <CustomerRequests />} />
            <Route path="/account" element={<AccountDetails />} />
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </div>
      </main>
    </div>
  );
}

function App() {
  return (
    <Router>
      <AppContent />
    </Router>
  );
}

export default App;
