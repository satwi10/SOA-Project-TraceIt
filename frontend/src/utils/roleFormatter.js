/**
 * Utility helper to format raw JWT role strings into human-readable labels.
 * e.g., 'ROLE_USER' -> 'User', 'ROLE_ADMIN' -> 'Admin', 'ROLE_COURIER' -> 'Courier'
 *
 * @param {string} role - The raw role string from JWT or backend
 * @returns {string} - Clean, formatted display role
 */
export const formatRole = (role) => {
  if (!role) return 'User';
  
  const ROLE_MAP = {
    'ROLE_USER': 'User',
    'ROLE_CUSTOMER': 'Customer',
    'CUSTOMER': 'Customer',
    'ROLE_ADMIN': 'Admin',
    'ROLE_COURIER': 'Courier',
    'ROLE_OPERATOR': 'Operator',
    'ROLE_DISPATCHER': 'Dispatcher',
    'ROLE_MANAGER': 'Manager',
    'USER': 'User',
    'ADMIN': 'Admin',
    'COURIER': 'Courier',
  };

  if (ROLE_MAP[role]) {
    return ROLE_MAP[role];
  }

  // Fallback: strip 'ROLE_' prefix if present and capitalize nicely
  const stripped = role.replace(/^ROLE_/, '');
  return stripped.charAt(0).toUpperCase() + stripped.slice(1).toLowerCase();
};
