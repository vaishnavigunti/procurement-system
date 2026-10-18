// One place that talks to the Spring Boot backend. Every page uses these helpers,
// so the token, error handling and URL live here only.
const BASE = (import.meta.env.VITE_API_URL ?? 'http://localhost:8080') + '/api/v1';
const TOKEN_KEY = 'procurement.token';

export const tokenStore = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (token) => localStorage.setItem(TOKEN_KEY, token),
  clear: () => localStorage.removeItem(TOKEN_KEY),
};

export class ApiError extends Error {
  constructor(status, message, fieldErrors = []) {
    super(message);
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

function buildUrl(path, params) {
  const url = new URL(BASE + path);
  Object.entries(params ?? {}).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') url.searchParams.set(key, value);
  });
  return url;
}

async function send(path, { method = 'GET', body, params } = {}) {
  const headers = {};
  const token = tokenStore.get();
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body !== undefined) headers['Content-Type'] = 'application/json';

  let response;
  try {
    response = await fetch(buildUrl(path, params), {
      method,
      headers,
      body: body !== undefined ? JSON.stringify(body) : undefined,
    });
  } catch {
    throw new ApiError(0, 'Cannot reach the server. Is the Spring Boot application running on ' + BASE + ' ?');
  }

  if (!response.ok) {
    let message = `Request failed (${response.status})`;
    let fieldErrors = [];
    try {
      const data = await response.json();
      message = data.message || message;
      fieldErrors = data.fieldErrors || [];
    } catch {
      // the body was not JSON, keep the default message
    }
    // An expired or invalid token: tell the app to go back to the login page.
    if (response.status === 401 && token) window.dispatchEvent(new Event('auth:expired'));
    throw new ApiError(response.status, message, fieldErrors);
  }
  return response;
}

async function json(path, options) {
  const response = await send(path, options);
  return response.status === 204 ? null : response.json();
}

export const api = {
  get: (path, params) => json(path, { params }),
  post: (path, body) => json(path, { method: 'POST', body: body ?? {} }),
  put: (path, body) => json(path, { method: 'PUT', body }),
  patch: (path, body) => json(path, { method: 'PATCH', body }),

  /** Downloads a file (PDF or Excel report) with the login token and saves it in the browser. */
  async download(path, params) {
    const response = await send(path, { params });
    const blob = await response.blob();
    const disposition = response.headers.get('Content-Disposition') || '';
    const match = /filename="?([^";]+)"?/.exec(disposition);
    const link = document.createElement('a');
    link.href = URL.createObjectURL(blob);
    link.download = match ? match[1] : 'report';
    document.body.appendChild(link);
    link.click();
    link.remove();
    URL.revokeObjectURL(link.href);
  },
};

export const errorText = (error) =>
  error instanceof ApiError && error.fieldErrors.length
    ? error.message + ': ' + error.fieldErrors.map((f) => `${f.field} ${f.message}`).join('; ')
    : error.message;
