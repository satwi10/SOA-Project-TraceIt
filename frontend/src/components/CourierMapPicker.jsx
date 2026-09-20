import React, { useEffect, useRef, useMemo } from 'react';
import { MapContainer, TileLayer, Marker, Popup, useMap, useMapEvents } from 'react-leaflet';
import L from 'leaflet';
import { Crosshair, MapPin } from 'lucide-react';

// Custom sleek courier marker icon using DivIcon
const createCourierMarkerIcon = (isDelivered = false) => {
  return L.divIcon({
    className: 'custom-leaflet-marker courier-marker',
    html: `
      <div class="courier-pin-wrapper ${isDelivered ? 'delivered' : ''}">
        <div class="courier-pin-halo"></div>
        <div class="courier-pin-head">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round">
            <path d="M10 17h4V5H2v12h3m15 0h2v-3.34a4 4 0 0 0-1.17-2.83L19 8h-5v9h2"/>
            <circle cx="7.5" cy="17.5" r="2.5"/>
            <circle cx="17.5" cy="17.5" r="2.5"/>
          </svg>
        </div>
        <div class="courier-pin-point"></div>
      </div>
    `,
    iconSize: [36, 46],
    iconAnchor: [18, 44],
    popupAnchor: [0, -42],
  });
};

// Component to handle map clicks & dragging events
const MapEventsHandler = ({ onLocationChange, disabled }) => {
  useMapEvents({
    click(e) {
      if (!disabled && onLocationChange) {
        onLocationChange(e.latlng.lat, e.latlng.lng);
      }
    },
  });
  return null;
};

// Component to smoothly sync map view when coordinates change from external input (like presets)
const MapViewSync = ({ lat, lng }) => {
  const map = useMap();
  const prevCoords = useRef({ lat, lng });

  useEffect(() => {
    // Invalidate map size to prevent gray tiles on initial load or container render
    const timer = setTimeout(() => {
      map.invalidateSize();
    }, 200);
    return () => clearTimeout(timer);
  }, [map]);

  useEffect(() => {
    if (
      !isNaN(lat) &&
      !isNaN(lng) &&
      (prevCoords.current.lat !== lat || prevCoords.current.lng !== lng)
    ) {
      prevCoords.current = { lat, lng };
      map.panTo([lat, lng], { animate: true, duration: 0.8 });
    }
  }, [lat, lng, map]);

  return null;
};

export const CourierMapPicker = ({
  latitude,
  longitude,
  onChange,
  checkpointName = '',
  disabled = false,
}) => {
  const markerRef = useRef(null);
  const numLat = parseFloat(latitude) || 12.9716;
  const numLng = parseFloat(longitude) || 77.5946;

  const markerIcon = useMemo(() => createCourierMarkerIcon(disabled), [disabled]);

  const handleMarkerDragEnd = () => {
    const marker = markerRef.current;
    if (marker && onChange) {
      const { lat, lng } = marker.getLatLng();
      onChange({
        latitude: lat.toFixed(6),
        longitude: lng.toFixed(6),
      });
    }
  };

  const handleMapClickCoord = (lat, lng) => {
    if (onChange && !disabled) {
      onChange({
        latitude: lat.toFixed(6),
        longitude: lng.toFixed(6),
      });
    }
  };

  return (
    <div className="map-picker-panel">
      {/* Map Header / Live Readout Ribbon */}
      <div className="map-picker-header">
        <div className="map-picker-title">
          <MapPin size={13} style={{ color: 'var(--accent-cobalt)' }} />
          <span>Interactive Dispatch Geolocation</span>
        </div>
        <div className="map-picker-coords mono">
          <span className="coord-chip">
            <span className="coord-label">LAT</span> {numLat.toFixed(4)}
          </span>
          <span className="coord-chip">
            <span className="coord-label">LNG</span> {numLng.toFixed(4)}
          </span>
        </div>
      </div>

      {/* Leaflet Map Frame */}
      <div className="map-container-frame">
        <MapContainer
          center={[numLat, numLng]}
          zoom={11}
          scrollWheelZoom={true}
          style={{ height: '280px', width: '100%', borderRadius: '3px' }}
          className="traceit-leaflet-map"
        >
          <TileLayer
            attribution='&copy; <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noreferrer">OpenStreetMap</a>'
            url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
            maxZoom={19}
          />

          <MapViewSync lat={numLat} lng={numLng} />
          <MapEventsHandler onLocationChange={handleMapClickCoord} disabled={disabled} />

          <Marker
            position={[numLat, numLng]}
            draggable={!disabled}
            icon={markerIcon}
            ref={markerRef}
            eventHandlers={{
              dragend: handleMarkerDragEnd,
            }}
          >
            <Popup className="traceit-map-popup">
              <div className="popup-inner">
                <div className="popup-badge">TARGET WAYPOINT</div>
                <div className="popup-title">{checkpointName || 'Selected Waypoint'}</div>
                <div className="popup-coords mono">
                  {numLat.toFixed(5)}, {numLng.toFixed(5)}
                </div>
                {!disabled && (
                  <div className="popup-hint">Drag pin or click map to move</div>
                )}
              </div>
            </Popup>
          </Marker>
        </MapContainer>

        {/* Map Overlay Instruction Banner */}
        <div className="map-instruction-banner">
          {disabled ? (
            <span>Shipment delivered. Waypoint position is locked.</span>
          ) : (
            <>
              <Crosshair size={12} />
              <span>Click map or drag marker to set coordinates</span>
            </>
          )}
        </div>
      </div>
    </div>
  );
};
