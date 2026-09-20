import React from 'react';
import { NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { Truck, PackagePlus, Search, Bell, LogOut, User, Navigation, Layers } from 'lucide-react';
import { formatRole } from '../utils/roleFormatter';

export const Navbar = () => {
  const { user, logout, isAuthenticated } = useAuth();
  const navigate = useNavigate();

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  if (!isAuthenticated) return null;

  const rawRole = (user?.role || '').toUpperCase();
  const isCourier = rawRole === 'ROLE_COURIER' || rawRole === 'COURIER';
  const isAdmin = rawRole === 'ROLE_ADMIN' || rawRole === 'ADMIN';
  const isCustomer = !isCourier && !isAdmin; // default for ROLE_CUSTOMER or legacy ROLE_USER

  return (
    <header className="navbar-container">
      <div className="navbar-brand">
        <Truck className="brand-icon" size={28} />
        <div>
          <span className="brand-title">TraceIt</span>
          <span className="brand-badge">PS013</span>
        </div>
      </div>

      <nav className="navbar-links">
        {/* Customer & Admin: Book Shipment */}
        {(isCustomer || isAdmin) && (
          <NavLink to="/book" className={({ isActive }) => (isActive ? 'nav-item active' : 'nav-item')}>
            <PackagePlus size={18} />
            <span>Book Shipment</span>
          </NavLink>
        )}

        {/* Everyone: Track Shipment */}
        <NavLink to="/track" className={({ isActive }) => (isActive ? 'nav-item active' : 'nav-item')}>
          <Search size={18} />
          <span>Track Shipment</span>
        </NavLink>

        {/* Courier & Admin: Courier Telemetry Console */}
        {(isCourier || isAdmin) && (
          <NavLink to="/courier" className={({ isActive }) => (isActive ? 'nav-item active' : 'nav-item')}>
            <Navigation size={18} />
            <span>Courier Console</span>
          </NavLink>
        )}

        {/* Admin only: Global Overview */}
        {isAdmin && (
          <NavLink to="/admin" className={({ isActive }) => (isActive ? 'nav-item active' : 'nav-item')}>
            <Layers size={18} />
            <span>Admin Overview</span>
          </NavLink>
        )}

        {/* Customer & Admin: Notifications */}
        {(isCustomer || isAdmin) && (
          <NavLink to="/notifications" className={({ isActive }) => (isActive ? 'nav-item active' : 'nav-item')}>
            <Bell size={18} />
            <span>Notifications</span>
          </NavLink>
        )}
      </nav>

      <div className="navbar-user">
        <div className="user-pill">
          <User size={16} />
          <span className="user-name">{user?.username || 'User'}</span>
          <span className="user-role">{formatRole(user?.role)}</span>
        </div>
        <button onClick={handleLogout} className="logout-btn" title="Log Out">
          <LogOut size={16} />
          <span>Logout</span>
        </button>
      </div>
    </header>
  );
};
