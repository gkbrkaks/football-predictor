import AsyncStorage from '@react-native-async-storage/async-storage';
import * as SecureStore from 'expo-secure-store';

/**
 * Small key/value store: the device keystore on iOS/Android (see storage.web.ts for the browser).
 * Some Android keystores cannot write or read: then the value goes to the app's private storage instead,
 * so settings (and the session, see services/session.ts) still survive closing the app.
 */
const fallbackKey = (key: string) => `nd_fallback_${key}`;

export const storage = {
  getItem: async (key: string): Promise<string | null> => {
    let value: string | null = null;
    try {
      value = await SecureStore.getItemAsync(key);
    } catch (e) {
      if (key === 'token') throw e; // session.ts handles a broken session entry itself
    }
    return value ?? (await AsyncStorage.getItem(fallbackKey(key)).catch(() => null));
  },
  setItem: async (key: string, value: string): Promise<void> => {
    try {
      await SecureStore.setItemAsync(key, value);
      await AsyncStorage.removeItem(fallbackKey(key)).catch(() => undefined);
    } catch (e) {
      if (key === 'token') throw e;
      await AsyncStorage.setItem(fallbackKey(key), value);
    }
  },
  deleteItem: async (key: string): Promise<void> => {
    await AsyncStorage.removeItem(fallbackKey(key)).catch(() => undefined);
    await SecureStore.deleteItemAsync(key);
  },
};
