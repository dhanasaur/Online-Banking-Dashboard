import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { authService } from '../services/api';

/**
 * Login/Register page component.
 * Clean, centered card with username/password form.
 * Toggles between login and register modes.
 */
function LoginPage({ onLogin }) {
  const navigate = useNavigate();
  const [isRegister, setIsRegister] = useState(false);
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError(null);

    try {
      const response = isRegister
        ? await authService.register({ username, password })
        : await authService.login({ username, password });

      const { token, username: user, role, userId } = response.data;
      localStorage.setItem('token', token);
      localStorage.setItem('username', user);
      localStorage.setItem('role', role);
      localStorage.setItem('userId', userId);
      onLogin(user, role, userId);
      navigate('/');
    } catch (err) {
      if (err.response && err.response.data) {
        setError(err.response.data.message || 'Authentication failed.');
      } else {
        setError('Unable to connect to server.');
      }
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="auth-page">
      <div className="auth-card">
        <div className="logo">
          <span className="logo-mark">N</span>
          Nexus Banking
        </div>
        <h1>{isRegister ? 'Create account' : 'Welcome back'}</h1>
        <p className="auth-subtitle">
          {isRegister
            ? 'Enter your details to get started.'
            : 'Sign in to your account to continue.'}
        </p>

        {error && <div className="alert alert-error">{error}</div>}

        <form onSubmit={handleSubmit}>
          <div className="form-group">
            <label htmlFor="auth-username">Username</label>
            <input
              type="text"
              id="auth-username"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              placeholder="Enter your username"
              required
              autoComplete="username"
            />
          </div>

          <div className="form-group">
            <label htmlFor="auth-password">Password</label>
            <input
              type="password"
              id="auth-password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="Enter your password"
              required
              autoComplete={isRegister ? 'new-password' : 'current-password'}
            />
          </div>

          <button type="submit" className="btn btn-primary btn-full" disabled={loading}>
            {loading ? (
              <span className="spinner" style={{ width: 14, height: 14, borderWidth: 2 }}></span>
            ) : isRegister ? 'Create account' : 'Sign in'}
          </button>
        </form>

        <div className="auth-toggle">
          {isRegister ? 'Already have an account?' : "Don't have an account?"}{' '}
          <button className="btn-link" onClick={() => { setIsRegister(!isRegister); setError(null); }}>
            {isRegister ? 'Sign in' : 'Create one'}
          </button>
        </div>
      </div>
    </div>
  );
}

export default LoginPage;
