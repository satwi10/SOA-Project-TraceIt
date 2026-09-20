import React, { useEffect, useRef, useMemo } from 'react';
import { MapContainer, TileLayer, Marker, Popup, Polyline, Tooltip, useMap } from 'react-leaflet';
import L from 'leaflet';
import { Navigation, Route, Clock, CheckCircle2, Radio } from 'lucide-react';

// Custom Marker for the live current shipment location (active pulse)
const createCurrentLocationIcon = (status) => {
  const isDelivered = status === 'DELIVERED';
  const colorClass = isDelivered ? 'status-delivered' : 'status-live';

  return L.divIcon({
    className: 'custom-leaflet-marker live-shipment-marker',
    html: `
      <div class="live-marker-wrapper ${colorClass}">
        ${!isDelivered ? '<div class="live-radar-pulse"></div>' : ''}
        <div class="live-marker-badge">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round">
            <path d="M12 2a8 8 0 0 0-8 8c0 5.25 8 12 8 12s8-6.75 8-12a8 8 0 0 0-8-8z"/>
            <circle cx="12" cy="10" r="3"/>
          </svg>
        </div>
        <div class="live-marker-arrow"></div>
      </div>
    `,
    iconSize: [36, 44],
    iconAnchor: [18, 42],
    popupAnchor: [0, -40],
  });
};

// Custom Waypoint Marker for historical audit trail checkpoints
const createWaypointIcon = (index, isOrigin = false) => {
  return L.divIcon({
    className: 'custom-leaflet-marker waypoint-marker',
    html: `
      <div class="waypoint-pin ${isOrigin ? 'origin-pin' : ''}">
        <div class="waypoint-dot">${isOrigin ? 'A' : index + 1}</div>
      </div>
    `,
    iconSize: [22, 22],
    iconAnchor: [11, 11],
    popupAnchor: [0, -14],
  });
};

// Component to dynamically adapt bounds or smooth pan on poll update
const MapCameraController = ({ positions, currentLat, currentLng }) => {
  const map = useMap();
  const initialFitDone = useRef(false);
  const prevCurrentCoords = useRef({ lat: currentLat, lng: currentLng });

  useEffect(() => {
    const timer = setTimeout(() => {
      map.invalidateSize();
    }, 200);
    return () => clearTimeout(timer);
  }, [map]);

  useEffect(() => {
    if (positions && positions.length > 0) {
      if (!initialFitDone.current) {
        if (positions.length === 1) {
          map.setView(positions[0], 12);
        } else {
          const bounds = L.latLngBounds(positions);
          map.fitBounds(bounds, { padding: [40, 40], maxZoom: 13 });
        }
        initialFitDone.current = true;
      }
    }
  }, [positions, map]);

  useEffect(() => {
    // If coordinates change during live polling, pan smoothly to the new position
    if (
      !isNaN(currentLat) &&
      !isNaN(currentLng) &&
      (prevCurrentCoords.current.lat !== currentLat || prevCurrentCoords.current.lng !== currentLng)
    ) {
      prevCurrentCoords.current = { lat: currentLat, lng: currentLng };
      map.panTo([currentLat, currentLng], { animate: true, duration: 1.0 });
    }
  }, [currentLat, currentLng, map]);

  return null;
};

export const TrackingRouteMap = ({
  trackingNumber,
  currentStatus,
  currentCheckpoint,
  currentLatitude,
  currentLongitude,
  history = [],
  lastUpdatedAt,
}) => {
  const currentLat = parseFloat(currentLatitude) || 12.9716;
  const currentLng = parseFloat(currentLongitude) || 77.5946;

  // Build clean ordered list of valid GPS coordinate points for route polyline
  const routePoints = useMemo(() => {
    const validHistory = (history || [])
      .filter((h) => h.latitude != null && h.longitude != null && !isNaN(h.latitude) && !isNaN(h.longitude))
      .map((h) => [parseFloat(h.latitude), parseFloat(h.longitude)]);

    // If current position is distinct or no history exists, include current
    if (validHistory.length === 0) {
      return [[currentLat, currentLng]];
    }

    return validHistory;
  }, [history, currentLat, currentLng]);

  const currentIcon = useMemo(() => createCurrentLocationIcon(currentStatus), [currentStatus]);

  const isDelivered = currentStatus === 'DELIVERED';

  return (
    <div className="panel route-map-panel" style={{ marginBottom: '1.25rem' }}>
      <div className="panel-header" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
          <Route size={15} style={{ color: 'var(--accent-cobalt)' }} />
          <span className="panel-title">Live Route & Telemetry Visualization</span>
        </div>
        <div style={{ display: 'flex', alignItems: 'center', gap: '0.6rem' }}>
          {!isDelivered && (
            <div className="pulse-indicator" style={{ padding: '2px 8px', fontSize: '10px' }}>
              <Radio size={10} className="spin" />
              <span>LIVE GPS FEED</span>
            </div>
          )}
          <span className="mono" style={{ fontSize: '11px', color: 'var(--ink-secondary)' }}>
            {history.length} Waypoints Recorded
          </span>
        </div>
      </div>

      <div className="panel-body" style={{ padding: 0, position: 'relative' }}>
        <div className="route-map-container">
          <MapContainer
            center={[currentLat, currentLng]}
            zoom={11}
            scrollWheelZoom={true}
            style={{ height: '340px', width: '100%' }}
            className="traceit-leaflet-map"
          >
            <TileLayer
              attribution='&copy; <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noreferrer">OpenStreetMap</a>'
              url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
              maxZoom={19}
            />

            <MapCameraController
              positions={routePoints}
              currentLat={currentLat}
              currentLng={currentLng}
            />

            {/* Historical Travel Path Polyline */}
            {routePoints.length > 1 && (
              <>
                {/* Background glow polyline */}
                <Polyline
                  positions={routePoints}
                  pathOptions={{
                    color: '#0047AB',
                    weight: 6,
                    opacity: 0.3,
                    lineCap: 'round',
                    lineJoin: 'round',
                  }}
                />
                {/* Foreground active route polyline */}
                <Polyline
                  positions={routePoints}
                  pathOptions={{
                    color: '#0047AB',
                    weight: 3.5,
                    opacity: 0.9,
                    dashArray: '6, 6',
                    lineCap: 'round',
                    lineJoin: 'round',
                  }}
                />
              </>
            )}

            {/* Historical Waypoints */}
            {history.map((item, idx) => {
              const lat = parseFloat(item.latitude);
              const lng = parseFloat(item.longitude);
              if (isNaN(lat) || isNaN(lng)) return null;

              const isLast = idx === history.length - 1;
              // Avoid duplicating current marker exactly at the last point
              if (isLast && Math.abs(lat - currentLat) < 0.0001 && Math.abs(lng - currentLng) < 0.0001) {
                return null;
              }

              return (
                <Marker
                  key={`wp-${idx}`}
                  position={[lat, lng]}
                  icon={createWaypointIcon(idx, idx === 0)}
                >
                  <Tooltip direction="top" offset={[0, -10]} opacity={0.95}>
                    <span className="mono" style={{ fontWeight: 600 }}>
                      Stop #{idx + 1}: {item.checkpointName}
                    </span>
                  </Tooltip>
                  <Popup className="traceit-map-popup">
                    <div className="popup-inner">
                      <div className="popup-badge">WAYPOINT #{idx + 1}</div>
                      <div className="popup-title">{item.checkpointName}</div>
                      <div style={{ fontSize: '11px', color: 'var(--ink-secondary)', marginBottom: '4px' }}>
                        Status: <strong>{item.status}</strong>
                      </div>
                      <div className="popup-coords mono">
                        {lat.toFixed(4)}, {lng.toFixed(4)}
                      </div>
                      <div className="popup-timestamp">
                        {item.recordedAt ? new Date(item.recordedAt).toLocaleString() : 'N/A'}
                      </div>
                    </div>
                  </Popup>
                </Marker>
              );
            })}

            {/* Active / Current Shipment Position Marker */}
            <Marker position={[currentLat, currentLng]} icon={currentIcon}>
              <Popup className="traceit-map-popup" autoPan={true}>
                <div className="popup-inner">
                  <div className="popup-badge" style={{ background: isDelivered ? 'var(--status-delivered-bg)' : 'var(--accent-cobalt)' }}>
                    {isDelivered ? 'FINAL DESTINATION' : 'CURRENT POSITION'}
                  </div>
                  <div className="popup-title">{currentCheckpoint || 'In Transit'}</div>
                  <div style={{ fontSize: '11px', color: 'var(--ink-secondary)', marginBottom: '4px' }}>
                    Status: <strong style={{ color: isDelivered ? 'var(--status-delivered-border)' : 'var(--accent-cobalt)' }}>{currentStatus}</strong>
                  </div>
                  <div className="popup-coords mono">
                    {currentLat.toFixed(5)}, {currentLng.toFixed(5)}
                  </div>
                  {lastUpdatedAt && (
                    <div className="popup-timestamp">
                      Updated: {new Date(lastUpdatedAt).toLocaleTimeString()}
                    </div>
                  )}
                </div>
              </Popup>
            </Marker>
          </MapContainer>

          {/* Map Status Bar Info Card */}
          <div className="route-map-info-bar">
            <div className="info-bar-item">
              <span className="info-label">Current Checkpoint</span>
              <span className="info-val">{currentCheckpoint || 'In Transit'}</span>
            </div>
            <div className="info-bar-divider" />
            <div className="info-bar-item">
              <span className="info-label">Active GPS Coordinate</span>
              <span className="info-val mono">
                {currentLat.toFixed(4)}, {currentLng.toFixed(4)}
              </span>
            </div>
            <div className="info-bar-divider" />
            <div className="info-bar-item">
              <span className="info-label">Waypoints</span>
              <span className="info-val mono">{history.length} logged</span>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
