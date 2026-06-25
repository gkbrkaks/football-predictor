import axios from 'axios';
import * as SecureStore from 'expo-secure-store';
import { API_BASE } from '../config';

export const api = axios.create({ baseURL: API_BASE });

let onUnauthorized: (() => void) | null = null;

export function setOnUnauthorized(callback: () => void) {
  onUnauthorized = callback;
}

export async function clearSession() {
  await SecureStore.deleteItemAsync('token');
  onUnauthorized?.();
}

api.interceptors.request.use(async (config) => {
  const token = await SecureStore.getItemAsync('token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

api.interceptors.response.use(
  (response) => response,
  async (error) => {
    if (error.response?.status === 401) {
      await SecureStore.deleteItemAsync('token');
      onUnauthorized?.();
    }
    return Promise.reject(error);
  }
);
