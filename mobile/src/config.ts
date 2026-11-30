import { Platform } from 'react-native';

// iOS simülatör: localhost
// Android emülatör: 10.0.2.2
// Fiziksel cihaz: Mac IP'nizi yazın, örn. http://192.168.1.10:8080/api
const DEV_API =
  Platform.OS === 'android'
    ? 'http://10.0.2.2:8080/api'
    : 'http://localhost:8080/api';

export const API_BASE = process.env.EXPO_PUBLIC_API_URL ?? DEV_API;

// A store build must talk to the real server over HTTPS (iOS blocks plain HTTP by default).
if (!__DEV__ && (!process.env.EXPO_PUBLIC_API_URL || !API_BASE.startsWith('https://'))) {
  console.error(`[config] Release build without an HTTPS EXPO_PUBLIC_API_URL (using ${API_BASE})`);
}

/** Required by App Review for subscriptions: shown on the paywall. */
export const TERMS_URL = process.env.EXPO_PUBLIC_TERMS_URL ?? 'https://example.com/terms';
export const PRIVACY_URL = process.env.EXPO_PUBLIC_PRIVACY_URL ?? 'https://example.com/privacy';
