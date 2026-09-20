import React from 'react';
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { AuthProvider, useAuth } from './context/AuthContext';
import { Navbar } from './components/Navbar';
import { ProtectedRoute } from './components/ProtectedRoute';
import { AuthPage } from './pages/AuthPage';
import { BookShipmentPage } from './pages/BookShipmentPage';
import { TrackShipmentPage } from './pages/TrackShipmentPage';
import { NotificationsPage } from './pages/NotificationsPage';
import { CourierConsolePage } from './pages/CourierConsolePage';
import { AdminOverviewPage } from './pages/AdminOverviewPage';
import './index.css';

// Component to dynamically direct the root "/" to the role's default landing page
const RoleHomeRedirect = () => {
  const { user } = useAuth();
  const rawRole = (user?.role || '').toUpperCase();
  if (rawRole === 'ROLE_COURIER' || rawRole === 'COURIER') {
    return <Navigate to="/courier" replace />;
  }
  if (rawRole === 'ROLE_ADMIN' || rawRole === 'ADMIN') {
    return <Navigate to="/admin" replace />;
  }
  return <Navigate to="/book" replace />;
};

function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <div className="app-layout">
          <Navbar />
          <main className="main-content">
            <Routes>
              {/* Public Route */}
              <Route path="/login" element={<AuthPage />} />

              {/* Customer Routes (Customer, Legacy User, Admin) */}
              <Route element={<ProtectedRoute allowedRoles={['ROLE_CUSTOMER', 'ROLE_USER', 'ROLE_ADMIN']} />}>
                <Route path="/book" element={<BookShipmentPage />} />
                <Route path="/notifications" element={<NotificationsPage />} />
              </Route>

              {/* Courier Routes (Courier, Admin) */}
              <Route element={<ProtectedRoute allowedRoles={['ROLE_COURIER', 'ROLE_ADMIN']} />}>
                <Route path="/courier" element={<CourierConsolePage />} />
              </Route>

              {/* Admin Routes (Admin only) */}
              <Route element={<ProtectedRoute allowedRoles={['ROLE_ADMIN']} />}>
                <Route path="/admin" element={<AdminOverviewPage />} />
              </Route>

              {/* Shared Routes (Accessible to all authenticated roles) */}
              <Route element={<ProtectedRoute />}>
                <Route path="/track" element={<TrackShipmentPage />} />
                <Route path="/" element={<RoleHomeRedirect />} />
              </Route>

              {/* Catch-all redirect */}
              <Route path="*" element={<Navigate to="/login" replace />} />
            </Routes>
          </main>
        </div>
      </BrowserRouter>
    </AuthProvider>
  );
}

export default App;
