import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import api from '../api/apiClient';
import { FileText, Copy, CheckCircle2, AlertTriangle, Send, Navigation, ArrowUpRight } from 'lucide-react';

export const BookShipmentPage = () => {
  const { user } = useAuth();
  const navigate = useNavigate();

  const [formData, setFormData] = useState({
    pickupAddress: '',
    deliveryAddress: '',
    packageDetails: '',
  });

  const [fieldErrors, setFieldErrors] = useState({});
  const [touched, setTouched] = useState({});
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [bookedShipment, setBookedShipment] = useState(null);
  const [copied, setCopied] = useState(false);

  const validateField = (name, value) => {
    let err = '';
    const trimmed = (value || '').trim();
    if (!trimmed) {
      err = 'This field is required.';
    }
    return err;
  };

  const handleBlur = (e) => {
    const { name, value } = e.target;
    setTouched((prev) => ({ ...prev, [name]: true }));
    const errorMsg = validateField(name, value);
    setFieldErrors((prev) => ({ ...prev, [name]: errorMsg }));
  };

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData((prev) => ({ ...prev, [name]: value }));
    setError('');
    // Clear error immediately on change
    if (fieldErrors[name]) {
      setFieldErrors((prev) => ({ ...prev, [name]: '' }));
    }
  };

  // Form is valid only if all 3 fields are non-empty
  const isFormValid =
    formData.pickupAddress.trim().length > 0 &&
    formData.deliveryAddress.trim().length > 0 &&
    formData.packageDetails.trim().length > 0;

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!isFormValid || loading) return;

    setLoading(true);
    setError('');
    setBookedShipment(null);

    try {
      // POST /api/shipments (customerId derived strictly from JWT by Gateway)
      const payload = {
        pickupAddress: formData.pickupAddress.trim(),
        deliveryAddress: formData.deliveryAddress.trim(),
        packageDetails: formData.packageDetails.trim(),
      };

      const response = await api.post('/api/shipments', payload);
      setBookedShipment(response.data);
      setFormData({ pickupAddress: '', deliveryAddress: '', packageDetails: '' });
      setFieldErrors({});
      setTouched({});
    } catch (err) {
      console.error(err);
      setError(
        err.response?.data?.message ||
        (typeof err.response?.data === 'string' ? err.response.data : null) ||
        'Shipment registration failed. Ensure API Gateway and Shipment Service are running.'
      );
    } finally {
      setLoading(false);
    }
  };

  const handleCopy = (text) => {
    navigator.clipboard.writeText(text);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  return (
    <div className="page-container">
      {/* Header */}
      <div className="page-header">
        <div className="header-meta-title">
          <div className="header-icon-box">
            <FileText size={16} />
          </div>
          <div>
            <h2>Book Shipment Manifest</h2>
            <p>Initiate carrier dispatch intake with automated GPS telemetry registration</p>
          </div>
        </div>

        <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
          <span className="mono" style={{ fontSize: '11px', color: 'var(--ink-secondary)' }}>
            OPERATOR ID: #{user?.userId || 'N/A'}
          </span>
        </div>
      </div>

      {/* Success Waybill Confirmation */}
      {bookedShipment && (
        <div className="waybill-voucher">
          <div className="waybill-header">
            <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
              <CheckCircle2 size={16} color="var(--status-delivered-bg)" />
              <span className="panel-title" style={{ fontSize: '13px' }}>Dispatch Waybill Generated</span>
            </div>
            <span className="status-badge status-badge-booked">
              {bookedShipment.status || 'BOOKED'}
            </span>
          </div>

          <p style={{ fontSize: '12px', color: 'var(--ink-secondary)' }}>
            Consignment registered in logistics database. Initial telemetry coordinates seeded.
          </p>

          <div className="waybill-tracking-box">
            <div style={{ flex: 1 }}>
              <span style={{ fontSize: '10px', textTransform: 'uppercase', color: 'var(--ink-secondary)', fontWeight: 700 }}>
                Waybill Telemetry Identifier
              </span>
              <div className="waybill-code">{bookedShipment.trackingNumber}</div>
            </div>

            <button
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={() => handleCopy(bookedShipment.trackingNumber)}
            >
              <Copy size={12} />
              <span>{copied ? 'Copied' : 'Copy'}</span>
            </button>
          </div>

          <div style={{ display: 'flex', gap: '0.75rem', marginTop: '1rem' }}>
            <button
              type="button"
              className="btn btn-primary"
              onClick={() => navigate(`/track?tn=${bookedShipment.trackingNumber}`)}
            >
              <Navigation size={14} />
              <span>Open Live Telemetry Console</span>
            </button>

            <button
              type="button"
              className="btn btn-secondary"
              onClick={() => setBookedShipment(null)}
            >
              Register Another Waybill
            </button>
          </div>
        </div>
      )}

      {error && (
        <div className="alert alert-error">
          <AlertTriangle size={16} />
          <span>{error}</span>
        </div>
      )}

      {/* Booking Form Panel */}
      <div className="panel">
        <div className="panel-header">
          <span className="panel-title">Freight Consignment Intake Form</span>
          <span className="mono" style={{ fontSize: '11px', color: 'var(--ink-secondary)' }}>CARRIER STANDARD V2.4</span>
        </div>

        <div className="panel-body">
          <form onSubmit={handleSubmit} noValidate>
            <div className="form-grid">
              <div className="form-group">
                <label htmlFor="pickupAddress">Pickup Location</label>
                <input
                  id="pickupAddress"
                  name="pickupAddress"
                  type="text"
                  className={`form-control ${fieldErrors.pickupAddress ? 'is-invalid' : ''}`}
                  placeholder="Street address, city, state"
                  value={formData.pickupAddress}
                  onChange={handleChange}
                  onBlur={handleBlur}
                />
                {fieldErrors.pickupAddress && (
                  <span className="form-field-error">
                    <AlertTriangle size={12} />
                    <span>{fieldErrors.pickupAddress}</span>
                  </span>
                )}
              </div>

              <div className="form-group">
                <label htmlFor="deliveryAddress">Delivery Destination</label>
                <input
                  id="deliveryAddress"
                  name="deliveryAddress"
                  type="text"
                  className={`form-control ${fieldErrors.deliveryAddress ? 'is-invalid' : ''}`}
                  placeholder="Street address, city, state"
                  value={formData.deliveryAddress}
                  onChange={handleChange}
                  onBlur={handleBlur}
                />
                {fieldErrors.deliveryAddress && (
                  <span className="form-field-error">
                    <AlertTriangle size={12} />
                    <span>{fieldErrors.deliveryAddress}</span>
                  </span>
                )}
              </div>
            </div>

            <div className="form-group">
              <label htmlFor="packageDetails">Package Description & Weight</label>
              <input
                id="packageDetails"
                name="packageDetails"
                type="text"
                className={`form-control ${fieldErrors.packageDetails ? 'is-invalid' : ''}`}
                placeholder="e.g. 2 boxes of electronics (5 kg)"
                value={formData.packageDetails}
                onChange={handleChange}
                onBlur={handleBlur}
              />
              {fieldErrors.packageDetails && (
                <span className="form-field-error">
                  <AlertTriangle size={12} />
                  <span>{fieldErrors.packageDetails}</span>
                </span>
              )}
            </div>

            <div style={{ marginTop: '1.25rem', display: 'flex', justifyContent: 'flex-start' }}>
              <button type="submit" className="btn btn-primary" disabled={!isFormValid || loading}>
                <Send size={14} />
                <span>{loading ? 'Submitting...' : 'Book Shipment'}</span>
              </button>
            </div>
          </form>
        </div>
      </div>
    </div>
  );
};
