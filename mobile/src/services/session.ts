import AsyncStorage from '@react-native-async-storage/async-storage';
import { storage } from '../utils/storage';

/**
 * The signed-in session token. Stored in the device keystore (SecureStore). On some Android devices the
 * keystore cannot write or read back its own entries (e.g. a key invalidated after a system update), so the
 * user was signed out every time the app was closed. Then the token goes to the app's private storage
 * instead (AsyncStorage), which is not encrypted but is only readable by this app.
 */
const KEY = 'token';
const FALLBACK_KEY = 'nd_session_fallback';
let memory: string | null | undefined; // undefined = not read yet

async function readSecure(): Promise<string | null> {
  try {
    return await storage.getItem(KEY);
  } catch {
    // unreadable entry (broken key): drop it so the next write can succeed
    await storage.deleteItem(KEY).catch(() => undefined);
    return null;
  }
}

export async function getSessionToken(): Promise<string | null> {
  if (memory !== undefined) return memory;
  memory = (await readSecure()) ?? (await AsyncStorage.getItem(FALLBACK_KEY).catch(() => null));
  return memory;
}

/** Writes to the keystore and reads it back: true only when the token will survive a restart there. */
async function writeSecure(token: string): Promise<boolean> {
  for (let attempt = 0; attempt < 2; attempt++) {
    try {
      if (attempt > 0) await storage.deleteItem(KEY);
      await storage.setItem(KEY, token);
      if ((await storage.getItem(KEY)) === token) return true;
    } catch {
      // try once more after deleting the entry
    }
  }
  return false;
}

/** Saves the token; returns false when it could only be kept in memory. */
export async function setSessionToken(token: string): Promise<boolean> {
  memory = token;
  if (await writeSecure(token)) {
    await AsyncStorage.removeItem(FALLBACK_KEY).catch(() => undefined);
    return true;
  }
  await storage.deleteItem(KEY).catch(() => undefined);
  try {
    await AsyncStorage.setItem(FALLBACK_KEY, token);
    return true;
  } catch (e) {
    console.warn('[session] token kept in memory only', e);
    return false;
  }
}

export async function clearSessionToken(): Promise<void> {
  memory = null;
  await storage.deleteItem(KEY).catch(() => undefined);
  await AsyncStorage.removeItem(FALLBACK_KEY).catch(() => undefined);
}
