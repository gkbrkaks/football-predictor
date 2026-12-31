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

/**
 * Store links used by "Uygulamayı paylaş". Google Play is derived from android.package in app.json;
 * the App Store link needs the numeric Apple ID (App Store Connect → App Information → Apple ID).
 */
// eslint-disable-next-line @typescript-eslint/no-require-imports
const ANDROID_PACKAGE: string | undefined = require('../app.json').expo?.android?.package;
const APPLE_APP_ID = process.env.EXPO_PUBLIC_APPLE_APP_ID;
/** The browser version of the app (ninetyduel.com/app). */
export const WEB_APP_URL = process.env.EXPO_PUBLIC_WEB_APP_URL ?? 'https://ninetyduel.com/app';

export const APP_STORE_URL: string | null =
  process.env.EXPO_PUBLIC_APP_STORE_URL ?? (APPLE_APP_ID ? `https://apps.apple.com/app/id${APPLE_APP_ID}` : null);
export const PLAY_STORE_URL: string | null =
  process.env.EXPO_PUBLIC_PLAY_STORE_URL ??
  (ANDROID_PACKAGE ? `https://play.google.com/store/apps/details?id=${ANDROID_PACKAGE}` : null);

/** Required by App Review for subscriptions: shown on the paywall. */
export const TERMS_URL = process.env.EXPO_PUBLIC_TERMS_URL ?? 'https://ninetyduel.com/terms/';
export const PRIVACY_URL = process.env.EXPO_PUBLIC_PRIVACY_URL ?? 'https://ninetyduel.com/privacy/';

/**
 * "Google ile devam et": the OAuth web client ID (Google Cloud → APIs & Services → Credentials). The Android
 * app asks Google for an ID token for this client; the server accepts the same ID. Empty: the button is hidden.
 * iOS additionally needs its own iOS client ID (and the URL scheme in app.config.js).
 */
export const GOOGLE_WEB_CLIENT_ID = process.env.EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID ?? '';
export const GOOGLE_IOS_CLIENT_ID = process.env.EXPO_PUBLIC_GOOGLE_IOS_CLIENT_ID ?? '';
