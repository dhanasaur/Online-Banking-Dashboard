import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { accountRequestService } from '../services/api';

/**
 * Customer Requests — shows the customer's request history and allows submitting new requests.
 */
function CustomerRequests() {
  const [requests, setRequests] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [success, setSuccess] = useState(null);
  const [reason, setReason] = useState('');
  const [submitting, setSubmitting] = useState(false);

  // Pagination
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [statusFilter, setStatusFilter] = useState('');

  const fetchRequests = async () => {
    setLoading(true);
    setError(null);
    try {
      const params = { page, size: 10 };
      if (statusFilter) params.status = statusFilter;
      const response = await accountRequestService.getRequests(params);
      setRequests(response.data.content || []);
      setTotalPages(response.data.totalPages || 0);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load requests.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchRequests();
  }, [page, statusFilter]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    setError(null);
    setSuccess(null);
    try {
      await accountRequestService.submitRequest({ reason: reason || null });
      setSuccess('Request submitted successfully! An admin will review it shortly.');
      setReason('');
      fetchRequests();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to submit request.');
    } finally {
      setSubmitting(false);
    }
  };

  const statusBadge = (status) => {
    const colors = {
      PENDING: { bg: 'rgba(255, 193, 7, 0.15)', color: '#ffc107', border: 'rgba(255, 193, 7, 0.3)' },
      APPROVED: { bg: 'rgba(76, 175, 80, 0.15)', color: '#4caf50', border: 'rgba(76, 175, 80, 0.3)' },
      DENIED: { bg: 'rgba(244, 67, 54, 0.15)', color: '#f44336', border: 'rgba(244, 67, 54, 0.3)' },
    };
    const style = colors[status] || colors.PENDING;
    return (
      <span style={{
        display: 'inline-block',
        padding: '3px 10px',
        borderRadius: '12px',
        fontSize: '11px',
        fontWeight: 600,
        textTransform: 'uppercase',
        letterSpacing: '0.5px',
        backgroundColor: style.bg,
        color: style.color,
        border: `1px solid ${style.border}`
      }}>
        {status}
      </span>
    );
  };

  return (
    <div>
      <Link to="/" className="back-link">← Back to accounts</Link>

      <div className="page-header">
        <h1>My Account Requests</h1>
        <p>Request additional accounts beyond the standard limit.</p>
      </div>

      {/* Submit Form */}
      <div className="card mb-4">
        <h3 className="mb-2">Submit a New Request</h3>
        <p className="text-secondary mb-4" style={{ fontSize: '13px' }}>
          If you've reached the account limit, submit a request for admin approval.
        </p>

        {error && <div className="alert alert-error mb-4">{error}</div>}
        {success && <div className="alert alert-success mb-4" style={{
          padding: '12px 16px',
          borderRadius: '8px',
          backgroundColor: 'rgba(76, 175, 80, 0.1)',
          border: '1px solid rgba(76, 175, 80, 0.3)',
          color: '#4caf50',
          fontSize: '13px'
        }}>{success}</div>}

        <form onSubmit={handleSubmit}>
          <div className="form-group">
            <label htmlFor="request-reason">Reason (optional)</label>
            <textarea
              id="request-reason"
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              placeholder="Tell us why you need an additional account..."
              rows={3}
              style={{
                width: '100%',
                padding: '10px 12px',
                borderRadius: '8px',
                border: '1px solid var(--color-border)',
                backgroundColor: 'var(--color-bg-primary)',
                color: 'var(--color-text-primary)',
                fontFamily: 'inherit',
                fontSize: '14px',
                resize: 'vertical'
              }}
            />
          </div>
          <button type="submit" className="btn btn-primary" disabled={submitting}>
            {submitting ? (
              <span className="spinner" style={{ width: 14, height: 14, borderWidth: 2 }}></span>
            ) : 'Submit Request'}
          </button>
        </form>
      </div>

      {/* Filters */}
      <div className="card mb-4">
        <div style={{ display: 'flex', gap: '12px', alignItems: 'center' }}>
          <label className="text-secondary" style={{ fontSize: '13px', whiteSpace: 'nowrap' }}>Filter by status:</label>
          <select
            value={statusFilter}
            onChange={(e) => { setStatusFilter(e.target.value); setPage(0); }}
            style={{ flex: 1, maxWidth: '200px' }}
          >
            <option value="">All</option>
            <option value="PENDING">Pending</option>
            <option value="APPROVED">Approved</option>
            <option value="DENIED">Denied</option>
          </select>
        </div>
      </div>

      {/* Request List */}
      <div className="card-flat">
        {loading ? (
          <div className="spinner-center"><div className="spinner"></div></div>
        ) : requests.length === 0 ? (
          <div className="empty-state">No requests found.</div>
        ) : (
          <>
            <div className="table-container">
              <table>
                <thead>
                  <tr>
                    <th>ID</th>
                    <th>Date</th>
                    <th>Status</th>
                    <th>Reason</th>
                    <th>Admin Note</th>
                    <th>Resulting Account</th>
                  </tr>
                </thead>
                <tbody>
                  {requests.map(req => (
                    <tr key={req.id}>
                      <td className="text-mono text-tertiary">#{req.id}</td>
                      <td>{new Date(req.createdAt).toLocaleString()}</td>
                      <td>{statusBadge(req.status)}</td>
                      <td>{req.reason || '—'}</td>
                      <td>{req.adminNote || '—'}</td>
                      <td className="text-mono">
                        {req.resultingAccountId ? (
                          <Link to={`/accounts/${req.resultingAccountId}`}>
                            Account #{req.resultingAccountId}
                          </Link>
                        ) : '—'}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {totalPages > 1 && (
              <div className="pagination" style={{ display: 'flex', justifyContent: 'center', alignItems: 'center', gap: '16px', marginTop: '24px' }}>
                <button className="btn btn-ghost btn-sm" disabled={page === 0} onClick={() => setPage(p => p - 1)}>
                  ← Previous
                </button>
                <span className="text-secondary" style={{ fontSize: '13px' }}>Page {page + 1} of {totalPages}</span>
                <button className="btn btn-ghost btn-sm" disabled={page >= totalPages - 1} onClick={() => setPage(p => p + 1)}>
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

export default CustomerRequests;
