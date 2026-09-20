import React, { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import api from '../api/apiClient';
import {
  ShieldAlert,
  Package,
  Layers,
  Search,
  RefreshCw,
  ExternalLink,
  MapPin,
  Calendar,
  AlertTriangle
} from 'lucide-react';

export const AdminOverviewPage = () => {
  const [shipments, setShipments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [filterText, setFilterText] = useState('');

  const fetchAllShipments = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await api.get('/api/shipments');
      setShipments(Array.isArray(res.data) ? res.data : []);
    } catch (err) {
      setError(
        err.response?.status === 403
          ? 'Access Denied: Administrator clearance required.'
          : 'Failed to retrieve system-wide shipments.'
      );
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchAllShipments();
  }, []);

  const filtered = shipments.filter((s) => {
    const q = filterText.toLowerCase();
    return (
      (s.trackingNumber && s.trackingNumber.toLowerCase().includes(q)) ||
      (s.status && s.status.toLowerCase().includes(q)) ||
      (s.pickupAddress && s.pickupAddress.toLowerCase().includes(q)) ||
      (s.deliveryAddress && s.deliveryAddress.toLowerCase().includes(q)) ||
      String(s.customerId).includes(q)
    );
  });

  return (
    <div className="page-container">
      {/* Header */}
      <div className="page-header">
        <div className="header-meta-title">
          <div className="header-icon-box" style={{ background: 'var(--accent-purple, #8b5cf6)' }}>
            <Layers size={16} />
          </div>
          <div>
            <h2>Global Shipment Administration & Audit</h2>
            <p>System-wide visibility across all customer bookings and waybill lifecycles</p>
          </div>
        </div>

        <button onClick={fetchAllShipments} className="btn btn-secondary" disabled={loading}>
          <RefreshCw size={14} className={loading ? 'spin' : ''} />
          <span>Refresh Audit</span>
        </button>
      </div>

      {/* Filter / Search Bar */}
      <div className="panel" style={{ padding: '0.85rem 1rem', marginBottom: '1.25rem' }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: '0.75rem' }}>
          <Search size={16} style={{ color: 'var(--ink-secondary)' }} />
          <input
            type="text"
            className="form-control"
            placeholder="Search by Tracking Number, Customer ID, Status, or Address..."
            value={filterText}
            onChange={(e) => setFilterText(e.target.value)}
          />
        </div>
      </div>

      {error && (
        <div className="alert alert-error" style={{ marginBottom: '1rem' }}>
          <AlertTriangle size={16} />
          <span>{error}</span>
        </div>
      )}

      {/* Shipments Table Panel */}
      <div className="panel">
        <div className="panel-header">
          <span className="panel-title">System Shipments Registry</span>
          <span className="mono" style={{ fontSize: '12px', color: 'var(--ink-secondary)' }}>
            Showing {filtered.length} of {shipments.length} Total Records
          </span>
        </div>

        <div className="panel-body" style={{ padding: 0 }}>
          {loading ? (
            <div style={{ padding: '2rem', textAlign: 'center', color: 'var(--ink-secondary)' }}>
              Loading system shipments...
            </div>
          ) : filtered.length === 0 ? (
            <div style={{ padding: '2rem', textAlign: 'center', color: 'var(--ink-secondary)' }}>
              No shipment records found matching criteria.
            </div>
          ) : (
            <div style={{ overflowX: 'auto' }}>
              <table style={{ width: '100%', borderCollapse: 'collapse', textAlign: 'left', fontSize: '13px' }}>
                <thead>
                  <tr style={{ background: 'var(--surface-sunken)', borderBottom: '1px solid var(--border-subtle)' }}>
                    <th style={{ padding: '0.75rem 1rem' }}>Waybill ID</th>
                    <th style={{ padding: '0.75rem 1rem' }}>Customer ID</th>
                    <th style={{ padding: '0.75rem 1rem' }}>Origin & Destination</th>
                    <th style={{ padding: '0.75rem 1rem' }}>Package Specs</th>
                    <th style={{ padding: '0.75rem 1rem' }}>Status</th>
                    <th style={{ padding: '0.75rem 1rem' }}>Created At</th>
                    <th style={{ padding: '0.75rem 1rem', textAlign: 'right' }}>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {filtered.map((s) => (
                    <tr key={s.id} style={{ borderBottom: '1px solid var(--border-subtle)' }}>
                      <td style={{ padding: '0.75rem 1rem' }}>
                        <span className="mono" style={{ fontWeight: 600, color: 'var(--accent-cobalt)' }}>
                          {s.trackingNumber}
                        </span>
                      </td>
                      <td style={{ padding: '0.75rem 1rem' }}>
                        <span className="mono">#{s.customerId}</span>
                      </td>
                      <td style={{ padding: '0.75rem 1rem', maxWidth: '280px' }}>
                        <div style={{ fontSize: '12px', color: 'var(--ink-primary)' }}>
                          <strong>From:</strong> {s.pickupAddress}
                        </div>
                        <div style={{ fontSize: '12px', color: 'var(--ink-secondary)', marginTop: '2px' }}>
                          <strong>To:</strong> {s.deliveryAddress}
                        </div>
                      </td>
                      <td style={{ padding: '0.75rem 1rem' }}>
                        <span style={{ fontSize: '12px' }}>{s.packageDetails || 'N/A'}</span>
                      </td>
                      <td style={{ padding: '0.75rem 1rem' }}>
                        <span className={`status-badge status-badge-${(s.status || 'booked').toLowerCase()}`}>
                          {s.status}
                        </span>
                      </td>
                      <td style={{ padding: '0.75rem 1rem' }}>
                        <span className="mono" style={{ fontSize: '11px', color: 'var(--ink-secondary)' }}>
                          {s.createdAt ? new Date(s.createdAt).toLocaleString() : '—'}
                        </span>
                      </td>
                      <td style={{ padding: '0.75rem 1rem', textAlign: 'right' }}>
                        <div style={{ display: 'flex', gap: '0.5rem', justifyContent: 'flex-end' }}>
                          <Link
                            to={`/track?tn=${s.trackingNumber}`}
                            className="btn btn-secondary btn-sm"
                            title="Live Telemetry"
                          >
                            <ExternalLink size={12} />
                            <span>Track</span>
                          </Link>
                          <Link
                            to={`/courier?tn=${s.trackingNumber}`}
                            className="btn btn-secondary btn-sm"
                            title="Courier Telemetry"
                          >
                            <span>Courier</span>
                          </Link>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
