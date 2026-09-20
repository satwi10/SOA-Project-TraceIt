import React, { useState, useEffect, useRef, useCallback } from 'react';
import { useSearchParams } from 'react-router-dom';
import api from '../api/apiClient';
import { TrackingRouteMap } from '../components/TrackingRouteMap';
import {
  Search,
  Radio,
  RefreshCw,
  AlertTriangle,
  MapPin,
  Clock,
  Compass,
  CheckCircle2,
  Navigation,
  Check,
  PackageCheck
} from 'lucide-react';

const STANDARD_MILESTONES = [
  { seq: 1, name: 'Booking Recorded', statusKey: 'BOOKED' },
  { seq: 2, name: 'Origin Hub Intake', statusKey: 'IN_TRANSIT' },
  { seq: 3, name: 'Line-Haul Transit', statusKey: 'IN_TRANSIT' },
  { seq: 4, name: 'Regional Hub Sort', statusKey: 'IN_TRANSIT' },
  { seq: 5, name: 'Out for Delivery', statusKey: 'OUT_FOR_DELIVERY' },
  { seq: 6, name: 'Consignee Delivery Completed', statusKey: 'DELIVERED' },
];

export const TrackShipmentPage = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const [trackingNumber, setTrackingNumber] = useState(searchParams.get('tn') || '');
  const [trackingData, setTrackingData] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [inputError, setInputError] = useState('');
  const [isPolling, setIsPolling] = useState(false);
  const [lastPollTime, setLastPollTime] = useState(null);

  const pollIntervalRef = useRef(null);

  // SWIFT-XXXXXXXX format check (SWIFT- followed by 8 alphanumeric chars)
  const SWIFT_REGEX = /^SWIFT-[A-Za-z0-9]{8}$/;

  const fetchTracking = useCallback(async (tn, isBackgroundPoll = false) => {
    if (!tn) return;
    if (!isBackgroundPoll) setLoading(true);

    try {
      const res = await api.get(`/api/tracking/${tn.trim()}`);
      setTrackingData(res.data);
      setError('');
      setInputError('');
      setLastPollTime(new Date());

      if (res.data?.currentStatus === 'DELIVERED') {
        setIsPolling(false);
        if (pollIntervalRef.current) {
          clearInterval(pollIntervalRef.current);
          pollIntervalRef.current = null;
        }
      } else {
        setIsPolling(true);
      }
    } catch (err) {
      console.warn('Tracking fetch error:', err);
      if (!isBackgroundPoll) {
        setTrackingData(null);
        setError(
          err.response?.status === 404
            ? `Telemetry record not found for waybill identifier "${tn}".`
            : 'Communication error with Tracking Microservice via API Gateway.'
        );
      }
    } finally {
      if (!isBackgroundPoll) setLoading(false);
    }
  }, []);

  const handleSearch = (e) => {
    e.preventDefault();
    const cleanTn = trackingNumber.trim();
    if (!cleanTn) {
      setInputError('This field is required.');
      return;
    }

    if (!SWIFT_REGEX.test(cleanTn)) {
      setInputError('Enter a valid tracking number (e.g. SWIFT-A1B2C3D4).');
      return;
    }

    setInputError('');
    setError('');
    setSearchParams({ tn: cleanTn });
    if (pollIntervalRef.current) {
      clearInterval(pollIntervalRef.current);
      pollIntervalRef.current = null;
    }
    fetchTracking(cleanTn);
  };

  const handleInputChange = (e) => {
    setTrackingNumber(e.target.value);
    if (inputError) setInputError('');
    if (error) setError('');
  };

  useEffect(() => {
    const tnFromUrl = searchParams.get('tn');
    if (tnFromUrl) {
      setTrackingNumber(tnFromUrl);
      fetchTracking(tnFromUrl);
    }

    return () => {
      if (pollIntervalRef.current) clearInterval(pollIntervalRef.current);
    };
  }, [searchParams, fetchTracking]);

  useEffect(() => {
    if (isPolling && trackingNumber && (!trackingData || trackingData.currentStatus !== 'DELIVERED')) {
      if (pollIntervalRef.current) clearInterval(pollIntervalRef.current);

      pollIntervalRef.current = setInterval(() => {
        fetchTracking(trackingNumber, true);
      }, 5000);
    }

    return () => {
      if (pollIntervalRef.current) clearInterval(pollIntervalRef.current);
    };
  }, [isPolling, trackingNumber, trackingData, fetchTracking]);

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

  // Build sequential timeline stages matching real history + pending steps
  const historyItems = trackingData?.history || [];
  const historyCount = historyItems.length;
  const isDelivered = trackingData?.currentStatus === 'DELIVERED';

  return (
    <div className="page-container">
      {/* Header */}
      <div className="page-header">
        <div className="header-meta-title">
          <div className="header-icon-box">
            <Compass size={16} />
          </div>
          <div>
            <h2>Live Courier & Freight Telemetry</h2>
            <p>Real-time courier waypoint check-ins and satellite location monitoring</p>
          </div>
        </div>

        {isPolling && !isDelivered && (
          <div className="pulse-indicator">
            <Radio size={12} className="spin" />
            <span>LIVE SYNC ACTIVE</span>
          </div>
        )}
      </div>

      {/* Query Search Form */}
      <div className="panel" style={{ padding: '0.85rem 1rem' }}>
        <form onSubmit={handleSearch} className="track-search-form" noValidate>
          <div style={{ flex: 1, position: 'relative' }}>
            <input
              type="text"
              className={`form-control form-control-mono ${inputError ? 'is-invalid' : ''}`}
              placeholder="e.g. SWIFT-A1B2C3D4"
              value={trackingNumber}
              onChange={handleInputChange}
            />
            {inputError && (
              <span className="form-field-error">
                <AlertTriangle size={12} />
                <span>{inputError}</span>
              </span>
            )}
          </div>
          <button type="submit" className="btn btn-primary" disabled={loading}>
            <Search size={14} />
            <span>{loading ? 'Searching...' : 'Track'}</span>
          </button>
        </form>
      </div>

      {error && (
        <div className="alert alert-error">
          <AlertTriangle size={16} />
          <span>{error}</span>
        </div>
      )}

      {trackingData && (
        <>
          {/* Interactive Live Route & Waypoint Map */}
          <TrackingRouteMap
            trackingNumber={trackingData.trackingNumber}
            currentStatus={trackingData.currentStatus}
            currentCheckpoint={trackingData.currentCheckpoint}
            currentLatitude={trackingData.currentLatitude}
            currentLongitude={trackingData.currentLongitude}
            history={trackingData.history || []}
            lastUpdatedAt={trackingData.lastUpdatedAt}
          />

          <div className="tracking-telemetry-grid">
          {/* Left Column: Data Cells */}
          <div className="telemetry-metric-panel">
            <div className="data-cell">
              <span className="data-cell-label">Waybill Code</span>
              <div className="data-cell-value" style={{ color: 'var(--accent-cobalt)' }}>
                {trackingData.trackingNumber}
              </div>
            </div>

            <div className="data-cell">
              <span className="data-cell-label">Current Status</span>
              <div style={{ marginTop: '0.35rem' }}>
                {getStatusBadge(trackingData.currentStatus)}
              </div>
            </div>

            <div className="data-cell">
              <span className="data-cell-label">
                <MapPin size={12} />
                <span>Active Checkpoint</span>
              </span>
              <div className="data-cell-value" style={{ fontSize: '13px' }}>
                {trackingData.currentCheckpoint || 'Hub Intake'}
              </div>
            </div>

            <div className="data-cell">
              <span className="data-cell-label">
                <Navigation size={12} />
                <span>GPS Coordinates</span>
              </span>
              <div className="data-cell-value" style={{ fontSize: '13px' }}>
                {trackingData.currentLatitude?.toFixed?.(4) || trackingData.currentLatitude},{' '}
                {trackingData.currentLongitude?.toFixed?.(4) || trackingData.currentLongitude}
              </div>
            </div>

            <div className="data-cell">
              <span className="data-cell-label">
                <Clock size={12} />
                <span>Last Telemetry Update</span>
              </span>
              <div className="data-cell-value" style={{ fontSize: '12px', color: 'var(--ink-secondary)' }}>
                {trackingData.lastUpdatedAt
                  ? new Date(trackingData.lastUpdatedAt).toLocaleString()
                  : 'N/A'}
              </div>
            </div>

            {/* Courier Dispatch Activity State Notice */}
            <div style={{ background: 'var(--bg-surface-subtle)', border: '1px solid var(--border-strong)', padding: '0.75rem', borderRadius: '4px' }}>
              {isDelivered ? (
                <div style={{ display: 'flex', alignItems: 'center', gap: '0.45rem', color: 'var(--success-text)', fontSize: '12px', fontWeight: 600 }}>
                  <CheckCircle2 size={14} />
                  <span>Delivery completed. Final waypoint verified.</span>
                </div>
              ) : (
                <div style={{ display: 'flex', flexDirection: 'column', gap: '0.35rem' }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: '0.45rem', color: 'var(--ink-secondary)', fontSize: '11px', fontWeight: 600 }}>
                    <RefreshCw size={11} className={isPolling ? 'spin' : ''} />
                    <span>Waiting for next courier waypoint update...</span>
                  </div>
                  {lastPollTime && (
                    <span className="mono" style={{ fontSize: '10px', color: 'var(--ink-muted)' }}>
                      Last checked: {lastPollTime.toLocaleTimeString()} (Auto-refreshes on courier scan)
                    </span>
                  )}
                </div>
              )}
            </div>
          </div>

          {/* Right Column: Sequential Checkpoint Timeline */}
          <div className="panel">
            <div className="panel-header">
              <span className="panel-title">Sequential Route Audit Trail</span>
              <span className="mono" style={{ fontSize: '11px', color: 'var(--ink-secondary)' }}>
                MILESTONES {Math.min(historyCount, 6)} / 6
              </span>
            </div>

            <div className="panel-body">
              <div className="sequential-timeline">
                {STANDARD_MILESTONES.map((milestone, idx) => {
                  const seqNum = milestone.seq;
                  const recorded = historyItems[idx];
                  const isCompleted = seqNum < historyCount || (seqNum === 6 && trackingData.currentStatus === 'DELIVERED');
                  const isActive = seqNum === historyCount && trackingData.currentStatus !== 'DELIVERED';
                  const isPending = seqNum > historyCount;

                  const nodeClass = isCompleted ? 'completed' : isActive ? 'active' : 'pending';

                  return (
                    <div key={seqNum} className={`milestone-node ${nodeClass}`}>
                      <div className="milestone-track">
                        <div className="milestone-seq-badge">
                          {isCompleted ? <Check size={12} strokeWidth={3} /> : seqNum}
                        </div>
                        <div className="milestone-track-line" />
                      </div>

                      <div className="milestone-details">
                        <div className="milestone-header-row">
                          <span className="milestone-name">
                            {recorded?.checkpointName || milestone.name}
                          </span>
                          {recorded ? (
                            getStatusBadge(recorded.status)
                          ) : (
                            <span className="mono" style={{ fontSize: '10px', color: 'var(--ink-muted)', textTransform: 'uppercase' }}>
                              {isPending ? 'Pending Dispatch' : 'Active Waypoint'}
                            </span>
                          )}
                        </div>

                        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: '0.2rem' }}>
                          <span className="milestone-coords">
                            {recorded ? `GPS: ${recorded.latitude}, ${recorded.longitude}` : 'Awaiting courier check-in'}
                          </span>

                          <span className="milestone-timestamp">
                            {recorded?.recordedAt ? new Date(recorded.recordedAt).toLocaleTimeString() : '—'}
                          </span>
                        </div>
                      </div>
                    </div>
                  );
                })}
              </div>
            </div>
          </div>
        </div>
      </>
    )}
  </div>
  );
};

