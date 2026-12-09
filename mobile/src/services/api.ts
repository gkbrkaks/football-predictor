import axios from 'axios';
import { getCurrentLocale } from '../i18n/languages';
import { clearSessionToken, getSessionToken } from './session';
import { API_BASE } from '../config';

export const api = axios.create({ baseURL: API_BASE });

let onUnauthorized: (() => void) | null = null;

export function setOnUnauthorized(callback: () => void) {
  onUnauthorized = callback;
}

export async function clearSession() {
  await clearSessionToken();
  onUnauthorized?.();
}

api.interceptors.request.use(async (config) => {
  const token = await getSessionToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  // server texts (errors, notifications, e-mails) in the app's language
  config.headers['X-App-Language'] = getCurrentLocale();
  return config;
});

api.interceptors.response.use(
  (response) => response,
  async (error) => {
    const status = error.response?.status;
    // The API answers 403 (not 401) to a missing, expired or invalid token. /auth/me is open to
    // every signed-in user, so a 403 there always means the stored session is no longer valid.
    const sessionInvalid =
      status === 401 || (status === 403 && String(error.config?.url ?? '').endsWith('/auth/me'));
    if (sessionInvalid) {
      await clearSessionToken();
      onUnauthorized?.();
    }
    return Promise.reject(error);
  }
);
