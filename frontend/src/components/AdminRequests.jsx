import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { accountRequestService } from '../services/api';

/**
 * Admin Requests — panel for admins to review and approve/deny account requests.
 */
function AdminRequests() {
  const [requests, setRequests] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  // Filters
  const [statusFilter, setStatusFilter] = useState('PENDING');
  const [userIdFilter, setUserIdFilter] = useState('');

  // Pagination
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);

  // Review Modal State
  const [reviewingRequest, setReviewingRequest] = useState(null);
  const [reviewAction, setReviewAction] = useState('');
  const [adminNote, setAdminNote] = useState('');
  const [accountNumber, setAccountNumber] = useState('');
  const [accountHolderName, setAccountHolderName] = useState('');
  const [accountType, setAccountType] = useState('Savings');
  const [reviewError, setReviewError] = useState(null);
  const [reviewLoading, setReviewLoading] = useState(false);

  const fetchRequests = async () => {
    setLoading(true);
    setError(null);
    try {
      const params = { page, size: 15 };
      if (statusFilter) params.status = statusFilter;
      if (userIdFilter) params.userId = parseInt(userIdFilter);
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
  }, [page]);

  const handleFilter = (e) => {
    e.preventDefault();
    setPage(0);
    fetchRequests();
  };

  const openReview = (req, action) => {
    setReviewingRequest(req);
    setReviewAction(action);
    setAdminNote('');
    setAccountNumber('');
    setAccountHolderName('');
    setAccountType('Savings');
    setReviewError(null);
  };

  const closeReview = () => {
    setReviewingRequest(null);
    setReviewAction('');
  };

  const handleReviewSubmit = async (e) => {
    e.preventDefault();
    setReviewLoading(true);
    setReviewError(null);
    try {
      const body = {
        status: reviewAction,
        adminNote: adminNote || null,
      };
      if (reviewAction === 'APPROVED') {
        body.accountNumber = accountNumber;
        body.accountHolderName = accountHolderName;
        body.accountType = accountType;
      }
      await accountRequestService.reviewRequest(reviewingRequest.id, body);
      closeReview();
      fetchRequests();
    } catch (err) {
      setReviewError(err.response?.data?.message || 'Failed to review request.');
    } finally {
      setReviewLoading(false);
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
        <h1>Account Requests (Admin)</h1>
        <p>Review and manage customer account overage requests.</p>
      </div>

      {/* Filters */}
      <div className="card mb-4">
        <h3 className="mb-4">Filters</h3>
        <form onSubmit={handleFilter}>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: '16px' }}>
            <div className="form-group mb-0">
              <label htmlFor="admin-req-status">Status</label>
              <select id="admin-req-status" value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)}>
                <option value="">All</option>
                <option value="PENDING">Pending</option>
                <option value="APPROVED">Approved</option>
                <option value="DENIED">Denied</option>
              </select>
            </div>
            <div className="form-group mb-0">
              <label htmlFor="admin-req-userId">User ID</label>
              <input
                type="number"
                id="admin-req-userId"
                value={userIdFilter}
                onChange={(e) => setUserIdFilter(e.target.value)}
                placeholder="Filter by user"
              />
            </div>
            <div className="form-group mb-0" style={{ display: 'flex', alignItems: 'flex-end', gap: '8px' }}>
              <button type="submit" className="btn btn-primary" style={{ flex: 1, height: '40px' }}>Search</button>
            </div>
          </div>
        </form>
      </div>

      {error && <div className="alert alert-error mb-4">{error}</div>}

      {/* Requests Table */}
      <div className="card-flat">
        {loading ? (
          <div className="spinner-center"><div className="spinner"></div></div>
        ) : requests.length === 0 ? (
          <div className="empty-state">No matching requests found.</div>
        ) : (
          <>
            <div className="table-container">
              <table>
                <thead>
                  <tr>
                    <th>ID</th>
                    <th>User ID</th>
                    <th>Date</th>
                    <th>Status</th>
                    <th>Reason</th>
                    <th>Admin Note</th>
                    <th>Resulting Account</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {requests.map(req => (
                    <tr key={req.id}>
                      <td className="text-mono text-tertiary">#{req.id}</td>
                      <td className="text-mono">#{req.userId}</td>
                      <td>{new Date(req.createdAt).toLocaleString()}</td>
                      <td>{statusBadge(req.status)}</td>
                      <td style={{ maxWidth: '200px', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                        {req.reason || '—'}
                      </td>
                      <td style={{ maxWidth: '200px', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                        {req.adminNote || '—'}
                      </td>
                      <td className="text-mono">
                        {req.resultingAccountId ? `#${req.resultingAccountId}` : '—'}
                      </td>
                      <td>
                        {req.status === 'PENDING' ? (
                          <div style={{ display: 'flex', gap: '6px' }}>
                            <button className="btn btn-sm" onClick={() => openReview(req, 'APPROVED')}
                              style={{ backgroundColor: 'rgba(76, 175, 80, 0.15)', color: '#4caf50', border: '1px solid rgba(76, 175, 80, 0.3)', padding: '4px 10px', height: 'auto', fontSize: '12px' }}>
                              Approve
                            </button>
                            <button className="btn btn-sm" onClick={() => openReview(req, 'DENIED')}
                              style={{ backgroundColor: 'rgba(244, 67, 54, 0.15)', color: '#f44336', border: '1px solid rgba(244, 67, 54, 0.3)', padding: '4px 10px', height: 'auto', fontSize: '12px' }}>
                              Deny
                            </button>
                          </div>
                        ) : (
                          <span className="text-tertiary" style={{ fontSize: '12px' }}>Reviewed</span>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {totalPages > 1 && (
              <div className="pagination" style={{ display: 'flex', justifyContent: 'center', alignItems: 'center', gap: '16px', marginTop: '24px' }}>
                <button className="btn btn-ghost btn-sm" disabled={page === 0} onClick={() => setPage(p => p - 1)}>← Previous</button>
                <span className="text-secondary" style={{ fontSize: '13px' }}>Page {page + 1} of {totalPages}</span>
                <button className="btn btn-ghost btn-sm" disabled={page >= totalPages - 1} onClick={() => setPage(p => p + 1)}>Next →</button>
              </div>
            )}
          </>
        )}
      </div>

      {/* Review Modal */}
      {reviewingRequest && (
        <div style={{
          position: 'fixed', top: 0, left: 0, right: 0, bottom: 0,
          backgroundColor: 'rgba(0, 0, 0, 0.6)', display: 'flex',
          justifyContent: 'center', alignItems: 'center', zIndex: 1000,
          backdropFilter: 'blur(4px)'
        }} onClick={closeReview}>
          <div className="card" style={{ maxWidth: 500, width: '90%', maxHeight: '90vh', overflow: 'auto' }} onClick={(e) => e.stopPropagation()}>
            <h3 className="mb-2">
              {reviewAction === 'APPROVED' ? '✅ Approve' : '❌ Deny'} Request #{reviewingRequest.id}
            </h3>
            <p className="text-secondary mb-4" style={{ fontSize: '13px' }}>
              User #{reviewingRequest.userId} — Reason: {reviewingRequest.reason || 'Not provided'}
            </p>

            {reviewError && <div className="alert alert-error mb-4">{reviewError}</div>}

            <form onSubmit={handleReviewSubmit}>
              {reviewAction === 'APPROVED' && (
                <>
                  <div className="form-group">
                    <label htmlFor="review-accountNumber">Account Number (10 digits)</label>
                    <input type="text" id="review-accountNumber" value={accountNumber}
                      onChange={(e) => setAccountNumber(e.target.value)}
                      required pattern="\d{10}" placeholder="e.g. 1234567890" />
                  </div>
                  <div className="form-group">
                    <label htmlFor="review-accountHolderName">Account Holder Name</label>
                    <input type="text" id="review-accountHolderName" value={accountHolderName}
                      onChange={(e) => setAccountHolderName(e.target.value)}
                      required placeholder="e.g. John Doe" />
                  </div>
                  <div className="form-group">
                    <label htmlFor="review-accountType">Account Type</label>
                    <select id="review-accountType" value={accountType} onChange={(e) => setAccountType(e.target.value)}>
                      <option value="Savings">Savings</option>
                      <option value="Checking">Checking</option>
                    </select>
                  </div>
                </>
              )}

              <div className="form-group">
                <label htmlFor="review-adminNote">Admin Note (optional)</label>
                <textarea id="review-adminNote" value={adminNote}
                  onChange={(e) => setAdminNote(e.target.value)}
                  placeholder="Add a note for the customer..."
                  rows={2}
                  style={{
                    width: '100%', padding: '10px 12px', borderRadius: '8px',
                    border: '1px solid var(--color-border)',
                    backgroundColor: 'var(--color-bg-primary)',
                    color: 'var(--color-text-primary)',
                    fontFamily: 'inherit', fontSize: '14px', resize: 'vertical'
                  }}
                />
              </div>

              <div style={{ display: 'flex', gap: '8px', justifyContent: 'flex-end' }}>
                <button type="button" className="btn btn-ghost" onClick={closeReview}>Cancel</button>
                <button type="submit" className="btn btn-primary" disabled={reviewLoading}>
                  {reviewLoading ? (
                    <span className="spinner" style={{ width: 14, height: 14, borderWidth: 2 }}></span>
                  ) : (reviewAction === 'APPROVED' ? 'Approve & Create Account' : 'Deny Request')}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}

export default AdminRequests;
