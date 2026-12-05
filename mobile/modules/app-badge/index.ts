import { Platform } from 'react-native';
import { requireOptionalNativeModule } from 'expo';

type AppBadgeModule = { setCountAsync(count: number): Promise<void> };

// null on Android, on the web and in builds made before this module existed
const native = Platform.OS === 'ios' ? requireOptionalNativeModule<AppBadgeModule>('AppBadge') : null;

/** Sets the iPhone app icon badge (0 clears it). No-op where the native module is missing. */
export async function setAppBadgeCount(count: number): Promise<void> {
  if (!native) return;
  try {
    await native.setCountAsync(Math.max(0, Math.floor(count)));
  } catch {
    // never let the badge break the screen that asked for it
  }
}
