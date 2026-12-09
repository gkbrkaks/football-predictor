import * as SecureStore from 'expo-secure-store';

/** Small key/value store: the device keystore on iOS/Android (see storage.web.ts for the browser). */
export const storage = {
  getItem: (key: string): Promise<string | null> => SecureStore.getItemAsync(key),
  setItem: (key: string, value: string): Promise<void> => SecureStore.setItemAsync(key, value),
  deleteItem: (key: string): Promise<void> => SecureStore.deleteItemAsync(key),
};
