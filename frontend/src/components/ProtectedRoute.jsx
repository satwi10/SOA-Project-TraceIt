import React from 'react';
import { Navigate, Outlet } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export const ProtectedRoute = ({ allowedRoles }) => {
  const { isAuthenticated, user, loading } = useAuth();

  if (loading) {
    return <div style={{ padding: '2rem', textAlign: 'center' }}>Loading session...</div>;
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" replace />;
  }

  if (allowedRoles && allowedRoles.length > 0) {
    const rawRole = (user?.role || '').toUpperCase();
    const normalizedRole = rawRole.startsWith('ROLE_') ? rawRole : `ROLE_${rawRole}`;

    const hasAccess = allowedRoles.some((r) => {
      const normR = r.toUpperCase().startsWith('ROLE_') ? r.toUpperCase() : `ROLE_${r.toUpperCase()}`;
      return normR === normalizedRole || normalizedRole === 'ROLE_ADMIN';
    });

    if (!hasAccess) {
      // Redirect to the default landing page for this user's role
      if (normalizedRole === 'ROLE_COURIER') {
        return <Navigate to="/courier" replace />;
      } else if (normalizedRole === 'ROLE_ADMIN') {
        return <Navigate to="/admin" replace />;
      } else {
        return <Navigate to="/book" replace />;
      }
    }
  }

  return <Outlet />;
};
