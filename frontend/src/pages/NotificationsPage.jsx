import React, { useState, useEffect } from 'react';
import { useAuth } from '../context/AuthContext';
import api from '../api/apiClient';
import { Bell, RefreshCw, AlertTriangle, ShieldCheck, Mail, CheckCircle2 } from 'lucide-react';

export const NotificationsPage = () => {
  const { user } = useAuth();
  const [notifications, setNotifications] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const fetchNotifications = async () => {
    setLoading(true);
    setError('');
    try {
      // GET /api/notifications/my-notifications (customerId derived strictly from JWT by Gateway)
      const res = await api.get('/api/notifications/my-notifications');
      const sorted = (res.data || []).sort(
        (a, b) => new Date(b.createdAt) - new Date(a.createdAt)
      );
      setNotifications(sorted);
    } catch (err) {
      console.error(err);
      setError('Unable to fetch audit events from Notification Service via Gateway.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchNotifications();
  }, [user]);

  return (
    <div className="page-container">
      {/* Header */}
      <div className="page-header">
        <div className="header-meta-title">
          <div className="header-icon-box">
            <Bell size={16} />
          </div>
          <div>
            <h2>Dispatch & Delivery Event Journal</h2>
            <p>Chronological audit log of automated system dispatch notifications</p>
          </div>
        </div>

        <button onClick={fetchNotifications} className="btn btn-secondary btn-sm" disabled={loading}>
          <RefreshCw size={12} className={loading ? 'spin' : ''} />
          <span>Refresh Journal</span>
        </button>
      </div>

      {error && (
        <div className="alert alert-error">
          <AlertTriangle size={16} />
          <span>{error}</span>
        </div>
      )}

      {/* Journal Table Panel */}
      <div className="panel">
        <div className="panel-header">
          <span className="panel-title">Audit Log Entries</span>
          <span className="mono" style={{ fontSize: '11px', color: 'var(--ink-secondary)' }}>
            RECORDS: {notifications.length}
          </span>
        </div>

        {loading ? (
          <div style={{ padding: '2rem', textAlign: 'center', color: 'var(--ink-secondary)' }}>
            <RefreshCw size={20} className="spin" style={{ margin: '0 auto 0.5rem auto' }} />
            <p className="mono" style={{ fontSize: '12px' }}>Loading authenticated event stream...</p>
          </div>
        ) : notifications.length === 0 ? (
          <div style={{ padding: '2.5rem', textAlign: 'center', color: 'var(--ink-secondary)' }}>
            <p className="mono" style={{ fontSize: '13px', color: 'var(--ink-primary)', fontWeight: 600 }}>
              NO AUDIT EVENTS LOGGED
            </p>
            <p style={{ fontSize: '12px', marginTop: '0.25rem' }}>
              System alert logs will record automatically as consignments advance across checkpoints.
            </p>
          </div>
        ) : (
          <>
            {/* Desktop / Tablet View Table */}
            <div className="audit-table-desktop">
              <table className="audit-journal-table">
                <thead>
                  <tr>
                    <th style={{ width: '80px' }}>Event ID</th>
                    <th style={{ width: '150px' }}>Timestamp</th>
                    <th style={{ width: '100px' }}>Channel</th>
                    <th style={{ width: '120px' }}>Consignment #</th>
                    <th>Notification Narrative</th>
                    <th style={{ width: '90px' }}>Status</th>
                  </tr>
                </thead>
                <tbody>
                  {notifications.map((n) => (
                    <tr key={n.id}>
                      <td className="mono" style={{ color: 'var(--ink-secondary)' }}>
                        #{n.id}
                      </td>
                      <td className="journal-timestamp">
                        {new Date(n.createdAt).toLocaleString()}
                      </td>
                      <td>
                        <span className="journal-channel-tag">{n.channel || 'EMAIL'}</span>
                      </td>
                      <td>
                        <span className="journal-shipment-id">SHP-{n.shipmentId}</span>
                      </td>
                      <td style={{ color: 'var(--ink-primary)', fontWeight: 500 }}>
                        {n.message}
                      </td>
                      <td>
                        <span className="status-badge status-badge-delivered" style={{ fontSize: '10px' }}>
                          {n.status || 'SENT'}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {/* Mobile View Stacked Cards */}
            <div className="audit-cards-mobile">
              {notifications.map((n) => (
                <div key={n.id} className="audit-card-item">
                  <div className="audit-card-header">
                    <div style={{ display: 'flex', alignItems: 'center', gap: '0.4rem' }}>
                      <span className="mono" style={{ fontWeight: 700, fontSize: '12px', color: 'var(--ink-primary)' }}>
                        #{n.id}
                      </span>
                      <span className="journal-shipment-id">SHP-{n.shipmentId}</span>
                    </div>
                    <span className="status-badge status-badge-delivered" style={{ fontSize: '10px' }}>
                      {n.status || 'SENT'}
                    </span>
                  </div>

                  <p className="audit-card-message">{n.message}</p>

                  <div className="audit-card-footer">
                    <span className="journal-timestamp">
                      {new Date(n.createdAt).toLocaleString()}
                    </span>
                    <span className="journal-channel-tag">{n.channel || 'EMAIL'}</span>
                  </div>
                </div>
              ))}
            </div>
          </>
        )}
      </div>
    </div>
  );
};
