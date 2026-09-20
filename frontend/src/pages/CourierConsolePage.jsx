import React, { useState, useEffect } from 'react';
import { useSearchParams } from 'react-router-dom';
import api from '../api/apiClient';
import { CourierMapPicker } from '../components/CourierMapPicker';
import {
  Truck,
  Send,
  Search,
  CheckCircle2,
  AlertTriangle,
  MapPin,
  Clock,
  Compass,
  Navigation,
  RefreshCw,
  ShieldCheck,
  Check
} from 'lucide-react';

const PRESET_CHECKPOINTS = [
  { name: 'Origin Hub Intake', status: 'IN_TRANSIT', lat: 12.9716, lng: 77.5946 },
  { name: 'Line-Haul Transit - Highway Checkpoint', status: 'IN_TRANSIT', lat: 13.0827, lng: 80.2707 },
  { name: 'Regional Hub Sorting Facility', status: 'IN_TRANSIT', lat: 17.3850, lng: 78.4867 },
  { name: 'Destination Last-Mile Facility', status: 'OUT_FOR_DELIVERY', lat: 19.0760, lng: 72.8777 },
  { name: 'Consignee Delivery Completed', status: 'DELIVERED', lat: 28.6139, lng: 77.2090 },
];

export const CourierConsolePage = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const [trackingNumber, setTrackingNumber] = useState(searchParams.get('tn') || '');
  const [trackingData, setTrackingData] = useState(null);
  const [loading, setLoading] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [successMsg, setSuccessMsg] = useState('');

  // Update Form State
  const [updateForm, setUpdateForm] = useState({
    status: 'IN_TRANSIT',
    checkpointName: 'Origin Hub Intake',
    latitude: '12.9716',
    longitude: '77.5946',
  });

  const fetchTracking = async (tn) => {
    if (!tn) return;
    setLoading(true);
    setError('');
    try {
      const res = await api.get(`/api/tracking/${tn.trim()}`);
      setTrackingData(res.data);
      if (res.data) {
        setUpdateForm((prev) => ({
          ...prev,
          latitude: res.data.currentLatitude != null ? String(res.data.currentLatitude) : prev.latitude,
          longitude: res.data.currentLongitude != null ? String(res.data.currentLongitude) : prev.longitude,
          status: res.data.currentStatus || prev.status,
          checkpointName: res.data.currentCheckpoint || prev.checkpointName,
        }));
      }
      setSearchParams({ tn: tn.trim() });
    } catch (err) {
      setTrackingData(null);
      setError(
        err.response?.status === 404
          ? `Waybill record "${tn}" not found in tracking registry.`
          : 'Failed to retrieve tracking data from Tracking Microservice.'
      );
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    const tnParam = searchParams.get('tn');
    if (tnParam) {
      setTrackingNumber(tnParam);
      fetchTracking(tnParam);
    }
  }, [searchParams]);

  const handleSearch = (e) => {
    e.preventDefault();
    if (!trackingNumber.trim()) {
      setError('Please enter a valid tracking number.');
      return;
    }
    fetchTracking(trackingNumber);
  };

  const handlePresetSelect = (e) => {
    const selectedName = e.target.value;
    const preset = PRESET_CHECKPOINTS.find((p) => p.name === selectedName);
    if (preset) {
      setUpdateForm({
        checkpointName: preset.name,
        status: preset.status,
        latitude: String(preset.lat),
        longitude: String(preset.lng),
      });
    } else {
      setUpdateForm((prev) => ({ ...prev, checkpointName: selectedName }));
    }
  };

  const handleUpdateSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSuccessMsg('');

    if (!trackingData || !trackingData.trackingNumber) {
      setError('Search for an active waybill before submitting updates.');
      return;
    }

    if (trackingData.currentStatus === 'DELIVERED') {
      setError('Cannot update: Shipment is already marked as DELIVERED.');
      return;
    }

    if (!updateForm.checkpointName.trim()) {
      setError('Checkpoint name is required.');
      return;
    }

    const lat = parseFloat(updateForm.latitude);
    const lng = parseFloat(updateForm.longitude);
    if (isNaN(lat) || isNaN(lng)) {
      setError('Latitude and Longitude must be valid decimal numbers.');
      return;
    }

    setSubmitting(true);
    try {
      const payload = {
        status: updateForm.status,
        checkpointName: updateForm.checkpointName.trim(),
        latitude: lat,
        longitude: lng,
      };

      const res = await api.patch(`/api/tracking/${trackingData.trackingNumber}/update`, payload);
      // Immediately refresh tracking history and summary with returned payload
      setTrackingData(res.data);
      setSuccessMsg(`Telemetry update dispatched successfully for ${trackingData.trackingNumber}. Checkpoint recorded: "${payload.checkpointName}".`);
    } catch (err) {
      if (err.response?.status === 409) {
        setError('409 Conflict: Shipment is already DELIVERED and cannot receive further updates.');
      } else if (err.response?.status === 403) {
        setError('Access Denied: Courier role clearance required.');
      } else {
        setError(err.response?.data?.message || 'Failed to submit telemetry update via API Gateway.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  const getStatusBadge = (status) => {
    const normalized = (status || '').toUpperCase();
    switch (normalized) {
      case 'DELIVERED':
        return <span className="status-badge status-badge-delivered">DELIVERED</span>;
      case 'OUT_FOR_DELIVERY':
        return <span className="status-badge status-badge-out_for_delivery">OUT FOR DELIVERY</span>;
      case 'IN_TRANSIT':
        return <span className="status-badge status-badge-in_transit">IN TRANSIT</span>;
      case 'BOOKED':
      default:
        return <span className="status-badge status-badge-booked">BOOKED</span>;
    }
  };

  const historyItems = trackingData?.history || [];
  const isDelivered = trackingData?.currentStatus === 'DELIVERED';

  return (
    <div className="page-container">
      {/* Header */}
      <div className="page-header">
        <div className="header-meta-title">
          <div className="header-icon-box" style={{ background: 'var(--accent-orange)' }}>
            <Truck size={16} />
          </div>
          <div>
            <h2>Courier Dispatch & Telemetry Console</h2>
            <p>Manual waypoint reporting and satellite status telemetry injection</p>
          </div>
        </div>
        <div className="user-role-badge">
          <ShieldCheck size={12} />
          <span>COURIER OPERATOR</span>
        </div>
      </div>

      {/* Waybill Lookup Panel */}
      <div className="panel" style={{ padding: '1rem', marginBottom: '1.25rem' }}>
        <form onSubmit={handleSearch} className="track-search-form" noValidate>
          <div style={{ flex: 1 }}>
            <input
              type="text"
              className="form-control form-control-mono"
              placeholder="Look up Waybill Identifier (e.g. SWIFT-E5BF125D)"
              value={trackingNumber}
              onChange={(e) => setTrackingNumber(e.target.value)}
            />
          </div>
          <button type="submit" className="btn btn-primary" disabled={loading}>
            <Search size={14} />
            <span>{loading ? 'Searching...' : 'Load Waybill'}</span>
          </button>
        </form>
      </div>

      {error && (
        <div className="alert alert-error" style={{ marginBottom: '1rem' }}>
          <AlertTriangle size={16} />
          <span>{error}</span>
        </div>
      )}

      {successMsg && (
        <div className="alert alert-success" style={{ marginBottom: '1rem' }}>
          <CheckCircle2 size={16} />
          <span>{successMsg}</span>
        </div>
      )}

      {trackingData && (
        <div className="grid-2-cols" style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '1.25rem' }}>
          {/* Left Column: Telemetry Injection Form */}
          <div className="panel">
            <div className="panel-header">
              <span className="panel-title">Dispatch Telemetry Update</span>
              <span className="mono" style={{ fontSize: '12px', color: 'var(--accent-cobalt)' }}>
                {trackingData.trackingNumber}
              </span>
            </div>

            <div className="panel-body">
              {isDelivered && (
                <div className="alert alert-success" style={{ marginBottom: '1rem' }}>
                  <CheckCircle2 size={16} />
                  <span><strong>Shipment is DELIVERED.</strong> Final destination reached. No further updates permitted.</span>
                </div>
              )}

              <form onSubmit={handleUpdateSubmit}>
                <div className="form-group">
                  <label htmlFor="checkpointPreset">Quick Checkpoint Preset</label>
                  <select
                    id="checkpointPreset"
                    className="form-control"
                    onChange={handlePresetSelect}
                    defaultValue=""
                    disabled={isDelivered}
                  >
                    <option value="" disabled>-- Select standard logistics milestone --</option>
                    {PRESET_CHECKPOINTS.map((cp) => (
                      <option key={cp.name} value={cp.name}>
                        {cp.name} ({cp.status})
                      </option>
                    ))}
                  </select>
                </div>

                <div className="form-group">
                  <label htmlFor="checkpointName">Checkpoint Name</label>
                  <input
                    id="checkpointName"
                    type="text"
                    className="form-control"
                    placeholder="e.g. Dallas Regional Distribution Center"
                    value={updateForm.checkpointName}
                    onChange={(e) => setUpdateForm({ ...updateForm, checkpointName: e.target.value })}
                    required
                    disabled={isDelivered}
                  />
                </div>

                <div className="form-group">
                  <label htmlFor="statusSelect">Telemetry Status Code</label>
                  <select
                    id="statusSelect"
                    className="form-control"
                    value={updateForm.status}
                    onChange={(e) => setUpdateForm({ ...updateForm, status: e.target.value })}
                    disabled={isDelivered}
                  >
                    <option value="BOOKED">BOOKED - Shipment Initiated</option>
                    <option value="IN_TRANSIT">IN_TRANSIT - In Active Route</option>
                    <option value="OUT_FOR_DELIVERY">OUT_FOR_DELIVERY - Last Mile Delivery</option>
                    <option value="DELIVERED">DELIVERED - Package Handed to Recipient</option>
                  </select>
                </div>

                {/* Interactive Leaflet Map for Waypoint Positioning */}
                <CourierMapPicker
                  latitude={updateForm.latitude}
                  longitude={updateForm.longitude}
                  checkpointName={updateForm.checkpointName}
                  disabled={isDelivered}
                  onChange={({ latitude, longitude }) =>
                    setUpdateForm((prev) => ({ ...prev, latitude, longitude }))
                  }
                />

                {/* Hidden Latitude & Longitude inputs preserving standard form behavior */}
                <input type="hidden" name="latitude" value={updateForm.latitude} />
                <input type="hidden" name="longitude" value={updateForm.longitude} />

                <div style={{ marginTop: '1.25rem' }}>
                  <button type="submit" className="btn btn-primary btn-block" disabled={submitting || isDelivered}>
                    <Send size={14} />
                    <span>{submitting ? 'Transmitting...' : isDelivered ? 'Delivery Complete' : 'Transmit Telemetry Update'}</span>
                  </button>
                </div>
              </form>
            </div>
          </div>

          {/* Right Column: Waybill Context & Milestone History */}
          <div className="panel">
            <div className="panel-header">
              <span className="panel-title">Waybill Checkpoint History</span>
              <span className="mono" style={{ fontSize: '11px', color: 'var(--ink-secondary)' }}>
                {historyItems.length} Checkpoints
              </span>
            </div>

            <div className="panel-body">
              {/* Waybill Status Summary */}
              <div style={{ background: 'var(--surface-sunken)', padding: '0.75rem', borderRadius: '4px', marginBottom: '1rem' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.35rem' }}>
                  <span style={{ fontSize: '11px', color: 'var(--ink-secondary)' }}>Current Status:</span>
                  <div>{getStatusBadge(trackingData.currentStatus)}</div>
                </div>
                <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '0.35rem' }}>
                  <span style={{ fontSize: '11px', color: 'var(--ink-secondary)' }}>Active Location:</span>
                  <span style={{ fontSize: '12px', fontWeight: 600 }}>{trackingData.currentCheckpoint || 'Hub'}</span>
                </div>
                <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                  <span style={{ fontSize: '11px', color: 'var(--ink-secondary)' }}>Coordinates:</span>
                  <span className="mono" style={{ fontSize: '11px' }}>
                    {trackingData.currentLatitude?.toFixed?.(4) || trackingData.currentLatitude}, {trackingData.currentLongitude?.toFixed?.(4) || trackingData.currentLongitude}
                  </span>
                </div>
              </div>

              {/* Checkpoint Timeline */}
              <div className="sequential-timeline" style={{ maxHeight: '350px', overflowY: 'auto' }}>
                {historyItems.map((item, idx) => (
                  <div key={idx} className="milestone-node completed">
                    <div className="milestone-track">
                      <div className="milestone-seq-badge">
                        <Check size={12} strokeWidth={3} />
                      </div>
                      {idx < historyItems.length - 1 && <div className="milestone-track-line" />}
                    </div>
                    <div className="milestone-details">
                      <div className="milestone-header-row">
                        <span className="milestone-name">{item.checkpointName}</span>
                        {getStatusBadge(item.status)}
                      </div>
                      <div style={{ display: 'flex', justifyContent: 'space-between', marginTop: '0.2rem' }}>
                        <span className="milestone-coords">GPS: {item.latitude}, {item.longitude}</span>
                        <span className="milestone-timestamp">
                          {item.recordedAt ? new Date(item.recordedAt).toLocaleTimeString() : '—'}
                        </span>
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

