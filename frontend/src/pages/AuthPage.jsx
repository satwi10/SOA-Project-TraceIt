import React, { useState, useEffect } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import api from '../api/apiClient';
import { ShieldCheck, Server, KeyRound, Lock, User, Mail, AlertTriangle, CheckCircle2 } from 'lucide-react';

export const AuthPage = () => {
  const location = useLocation();
  const [isLogin, setIsLogin] = useState(true);
  const [formData, setFormData] = useState({
    username: '',
    email: '',
    password: '',
    role: 'CUSTOMER',
  });
  const [fieldErrors, setFieldErrors] = useState({});
  const [touched, setTouched] = useState({});
  const [error, setError] = useState('');
  const [successMsg, setSuccessMsg] = useState('');
  const [loading, setLoading] = useState(false);

  const { login } = useAuth();
  const navigate = useNavigate();

  useEffect(() => {
    const params = new URLSearchParams(location.search);
    if (params.get('expired') === 'true') {
      const msg = params.get('message') || 'Your session expired — please log in again.';
      setError(msg);
    }
  }, [location.search]);

  const validateField = (name, value) => {
    let err = '';
    const trimmed = (value || '').trim();

    if (name === 'username') {
      if (!trimmed) {
        err = 'This field is required.';
      } else if (!isLogin && value !== trimmed) {
        err = 'Username cannot contain leading or trailing spaces.';
      }
    } else if (name === 'email' && !isLogin) {
      if (!trimmed) {
        err = 'This field is required.';
      } else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(trimmed)) {
        err = 'Enter a valid email address (e.g. name@company.com).';
      }
    } else if (name === 'password') {
      if (!value) {
        err = 'This field is required.';
      } else if (!isLogin && value.length < 8) {
        err = 'Password must be at least 8 characters long.';
      }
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
    // Clear error immediately when user begins editing
    if (fieldErrors[name]) {
      setFieldErrors((prev) => ({ ...prev, [name]: '' }));
    }
  };

  const validateAll = () => {
    const errors = {};
    const fieldsToValidate = isLogin ? ['username', 'password'] : ['username', 'email', 'password'];

    fieldsToValidate.forEach((f) => {
      const err = validateField(f, formData[f]);
      if (err) errors[f] = err;
    });

    setTouched(fieldsToValidate.reduce((acc, f) => ({ ...acc, [f]: true }), {}));
    setFieldErrors(errors);
    return Object.keys(errors).length === 0;
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSuccessMsg('');

    if (!validateAll()) return;

    setLoading(true);

    try {
      if (isLogin) {
        // POST /api/auth/login
        const res = await api.post('/api/auth/login', {
          username: formData.username.trim(),
          password: formData.password,
        });

        if (res.data && res.data.token) {
          login(res.data.token);
          // Parse token role to redirect to appropriate landing page
          try {
            const parts = res.data.token.split('.');
            const payload = JSON.parse(atob(parts[1]));
            const userRole = (payload.role || '').toUpperCase();
            if (userRole === 'ROLE_COURIER' || userRole === 'COURIER') {
              navigate('/courier');
            } else if (userRole === 'ROLE_ADMIN' || userRole === 'ADMIN') {
              navigate('/admin');
            } else {
              navigate('/book');
            }
          } catch {
            navigate('/book');
          }
        } else {
          setError('Authentication token payload missing from gateway response.');
        }
      } else {
        // POST /api/auth/register
        const res = await api.post('/api/auth/register', {
          username: formData.username.trim(),
          email: formData.email.trim(),
          password: formData.password,
          role: formData.role,
        });

        setSuccessMsg(typeof res.data === 'string' ? res.data : 'Account registered successfully. Proceed to login.');
        setIsLogin(true);
        setFormData({ username: formData.username.trim(), email: '', password: '', role: 'CUSTOMER' });
        setFieldErrors({});
        setTouched({});
      }
    } catch (err) {
      const message =
        err.response?.data?.message ||
        (typeof err.response?.data === 'string' ? err.response.data : null) ||
        (err.response?.status === 401
          ? 'Invalid credentials provided. Check username and password.'
          : err.response?.status === 400
          ? (err.response?.data || 'Registration error: Username or email already registered.')
          : 'Failed to communicate with API Gateway (Port 8080).');
      setError(message);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="auth-card-layout">
      <div className="auth-form-card">
        <div style={{ marginBottom: '1.5rem' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', marginBottom: '0.25rem' }}>
            <span className="mono-bold" style={{ fontSize: '15px', color: 'var(--accent-cobalt)' }}>TRACEIT</span>
            <span className="brand-badge">B2B LOGISTICS</span>
          </div>
          <p style={{ color: 'var(--ink-secondary)', fontSize: '12px' }}>
            Freight Telemetry & Courier Dispatch Portal
          </p>
        </div>

        <div className="auth-tabs-bar">
          <button
            type="button"
            className={`auth-tab-btn ${isLogin ? 'active' : ''}`}
            onClick={() => {
              setIsLogin(true);
              setError('');
              setSuccessMsg('');
              setFieldErrors({});
              setTouched({});
            }}
          >
            Operator Login
          </button>
          <button
            type="button"
            className={`auth-tab-btn ${!isLogin ? 'active' : ''}`}
            onClick={() => {
              setIsLogin(false);
              setError('');
              setSuccessMsg('');
              setFieldErrors({});
              setTouched({});
            }}
          >
            Account Registration
          </button>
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

        <form onSubmit={handleSubmit} noValidate>
          <div className="form-group">
            <label htmlFor="username">Username</label>
            <input
              id="username"
              name="username"
              type="text"
              className={`form-control ${fieldErrors.username ? 'is-invalid' : ''}`}
              placeholder="e.g. ops_dispatcher"
              value={formData.username}
              onChange={handleChange}
              onBlur={handleBlur}
            />
            {fieldErrors.username && (
              <span className="form-field-error">
                <AlertTriangle size={12} />
                <span>{fieldErrors.username}</span>
              </span>
            )}
          </div>

          {!isLogin && (
            <>
              <div className="form-group">
                <label htmlFor="email">Work Email</label>
                <input
                  id="email"
                  name="email"
                  type="email"
                  className={`form-control ${fieldErrors.email ? 'is-invalid' : ''}`}
                  placeholder="name@company.com"
                  value={formData.email}
                  onChange={handleChange}
                  onBlur={handleBlur}
                />
                {fieldErrors.email && (
                  <span className="form-field-error">
                    <AlertTriangle size={12} />
                    <span>{fieldErrors.email}</span>
                  </span>
                )}
              </div>

              <div className="form-group">
                <label htmlFor="role">Account Role</label>
                <select
                  id="role"
                  name="role"
                  className="form-control"
                  value={formData.role}
                  onChange={handleChange}
                >
                  <option value="CUSTOMER">Customer (Book & Track Freight)</option>
                  <option value="COURIER">Courier (Dispatch & Telemetry Updates)</option>
                </select>
                <span style={{ fontSize: '11px', color: 'var(--ink-secondary)', marginTop: '0.25rem', display: 'block' }}>
                  Select your operational clearance. Administrator privileges require authorized provisioning.
                </span>
              </div>
            </>
          )}

          <div className="form-group">
            <label htmlFor="password">Password</label>
            <input
              id="password"
              name="password"
              type="password"
              className={`form-control ${fieldErrors.password ? 'is-invalid' : ''}`}
              placeholder={isLogin ? 'Enter password' : 'Minimum 8 characters'}
              value={formData.password}
              onChange={handleChange}
              onBlur={handleBlur}
            />
            {fieldErrors.password && (
              <span className="form-field-error">
                <AlertTriangle size={12} />
                <span>{fieldErrors.password}</span>
              </span>
            )}
          </div>

          <div style={{ marginTop: '1.25rem' }}>
            <button type="submit" className="btn btn-primary btn-block" disabled={loading}>
              <KeyRound size={14} />
              <span>{loading ? 'Authenticating...' : isLogin ? 'Authenticate & Enter' : 'Submit Registration'}</span>
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
