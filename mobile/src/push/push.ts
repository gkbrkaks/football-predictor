import { Linking, PermissionsAndroid, Platform } from 'react-native';
import * as SecureStore from 'expo-secure-store';
import type { Messaging, RemoteMessage } from '@react-native-firebase/messaging';
import { deviceService } from '../services/deviceService';

type MessagingModule = typeof import('@react-native-firebase/messaging');
type Fcm = { api: MessagingModule; m: Messaging };
export type PushData = Record<string, string>;
export type PushPermission = 'granted' | 'denied' | 'undetermined' | 'unavailable';

const PROMPT_KEY = 'pushPromptShown';
const TOKEN_KEY = 'pushToken';

/**
 * Firebase messaging (modular API), or null when this build has no Firebase (web preview,
 * Expo Go, a build made without GoogleService-Info.plist / google-services.json).
 */
function fcm(): Fcm | null {
  if (Platform.OS !== 'ios' && Platform.OS !== 'android') return null;
  try {
    // required lazily: importing it in a build without the native module would throw at startup
    // eslint-disable-next-line @typescript-eslint/no-require-imports
    const app = require('@react-native-firebase/app') as typeof import('@react-native-firebase/app');
    if (!app.getApps().length) return null;
    // eslint-disable-next-line @typescript-eslint/no-require-imports
    const api = require('@react-native-firebase/messaging') as MessagingModule;
    return { api, m: api.getMessaging() };
  } catch {
    return null;
  }
}

export function pushAvailable(): boolean {
  return fcm() != null;
}

/** Must run at app start (module scope): Android warns when a message arrives without one. */
export function initPushBackgroundHandler() {
  const f = fcm();
  if (f) f.api.setBackgroundMessageHandler(f.m, async () => undefined);
}

export async function getPermission(): Promise<PushPermission> {
  const f = fcm();
  if (!f) return 'unavailable';
  if (Platform.OS === 'android') {
    if (Platform.Version < 33) return 'granted';
    const ok = await PermissionsAndroid.check(PermissionsAndroid.PERMISSIONS.POST_NOTIFICATIONS);
    return ok ? 'granted' : 'undetermined';
  }
  const status = await f.api.hasPermission(f.m);
  if (status === 1 || status === 2) return 'granted'; // AUTHORIZED / PROVISIONAL
  if (status === 0) return 'denied';
  return 'undetermined';
}

/** Shows the system prompt (once on iOS). Returns the resulting permission. */
export async function requestPermission(): Promise<PushPermission> {
  const f = fcm();
  if (!f) return 'unavailable';
  if (Platform.OS === 'android') {
    if (Platform.Version < 33) return 'granted';
    const r = await PermissionsAndroid.request(PermissionsAndroid.PERMISSIONS.POST_NOTIFICATIONS);
    return r === PermissionsAndroid.RESULTS.GRANTED ? 'granted' : 'denied';
  }
  const status = await f.api.requestPermission(f.m);
  return status === 1 || status === 2 ? 'granted' : 'denied';
}

/** Sends this install's FCM token to the server (no-op without permission). */
export async function registerDevice(): Promise<void> {
  const f = fcm();
  if (!f || (await getPermission()) !== 'granted') return;
  const token = await f.api.getToken(f.m);
  if (!token) return;
  await deviceService.register(token, Platform.OS === 'ios' ? 'IOS' : 'ANDROID');
  await SecureStore.setItemAsync(TOKEN_KEY, token).catch(() => undefined);
}

/** Logout: this phone stops receiving the account's pushes. Never blocks the logout. */
export async function unregisterDevice(): Promise<void> {
  try {
    const f = fcm();
    const token = (await SecureStore.getItemAsync(TOKEN_KEY)) ?? (f ? await f.api.getToken(f.m) : null);
    if (token) await deviceService.unregister(token);
  } catch {
    // offline / expired session: the server drops the token on the next failed push
  }
}

export function onTokenRefresh(listener: () => void): () => void {
  const f = fcm();
  return f ? f.api.onTokenRefresh(f.m, () => listener()) : () => undefined;
}

export function onForegroundMessage(listener: (title: string, body: string, data: PushData) => void): () => void {
  const f = fcm();
  if (!f) return () => undefined;
  return f.api.onMessage(f.m, async (msg: RemoteMessage) => {
    const title = msg.notification?.title ?? '';
    const body = msg.notification?.body ?? '';
    // a badge-only push (the server keeps the app icon count right) has nothing to show
    if (!title.trim() && !body.trim()) return;
    listener(title, body, (msg.data ?? {}) as PushData);
  });
}

/** Taps while the app was in the background, and the tap that cold-started it. */
export function onNotificationTap(listener: (data: PushData) => void): () => void {
  const f = fcm();
  if (!f) return () => undefined;
  f.api.getInitialNotification(f.m)
    .then((msg: RemoteMessage | null) => msg?.data && listener(msg.data as PushData))
    .catch(() => undefined);
  return f.api.onNotificationOpenedApp(f.m, (msg: RemoteMessage) => {
    if (msg?.data) listener(msg.data as PushData);
  });
}

/** True once: the custom "should we notify you?" question was not asked yet. */
export async function shouldAskAfterCoupon(): Promise<boolean> {
  if ((await getPermission()) !== 'undetermined') return false;
  const shown = await SecureStore.getItemAsync(PROMPT_KEY).catch(() => null);
  return !shown;
}

export async function markAskedAfterCoupon(): Promise<void> {
  await SecureStore.setItemAsync(PROMPT_KEY, '1').catch(() => undefined);
}

export function openSystemSettings() {
  Linking.openSettings().catch(() => undefined);
}
