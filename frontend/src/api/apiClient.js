import axios from 'axios';

// All API requests route through API Gateway (relative '/api/...' in production via Nginx, or Vite proxy in dev)
const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL ?? '',
  headers: {
    'Content-Type': 'application/json',
  },
});

// Interceptor to attach Authorization Bearer token from localStorage
api.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('token');
    if (token) {
      config.headers['Authorization'] = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

// Interceptor to handle auth failures globally
api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response && error.response.status === 401) {
      // If unauthorized and not already on login page, clear token and redirect with expiry notification
      if (!window.location.pathname.startsWith('/login')) {
        localStorage.removeItem('token');
        localStorage.removeItem('user');
        const sessionMessage = error.response.data?.message || 'Your session expired — please log in again.';
        window.location.href = `/login?expired=true&message=${encodeURIComponent(sessionMessage)}`;
      }
    }
    return Promise.reject(error);
  }
);

export default api;
