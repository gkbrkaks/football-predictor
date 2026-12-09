import { storage } from '../utils/storage';

/**
 * The signed-in session token. Kept in memory as well as in the device store: on some Android devices the
 * keystore cannot write (e.g. data restored from a backup made with a key that no longer exists).
 * Then the user still signs in, the session only lasts until the app is closed.
 */
const KEY = 'token';
let memory: string | null | undefined; // undefined = not read yet

export async function getSessionToken(): Promise<string | null> {
  if (memory !== undefined) return memory;
  try {
    memory = await storage.getItem(KEY);
  } catch {
    // unreadable entry (broken key): drop it so the next write can succeed
    await storage.deleteItem(KEY).catch(() => undefined);
    memory = null;
  }
  return memory;
}

/** Saves the token; returns false when it could only be kept in memory. */
export async function setSessionToken(token: string): Promise<boolean> {
  memory = token;
  try {
    await storage.setItem(KEY, token);
    return true;
  } catch {
    try {
      await storage.deleteItem(KEY);
      await storage.setItem(KEY, token);
      return true;
    } catch (e) {
      console.warn('[session] token kept in memory only', e);
      return false;
    }
  }
}

export async function clearSessionToken(): Promise<void> {
  memory = null;
  await storage.deleteItem(KEY).catch(() => undefined);
}
