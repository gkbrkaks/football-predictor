import { setAppBadgeCount } from '../../modules/app-badge';
import { notificationService } from '../services/notificationService';

export { setAppBadgeCount };

/**
 * Sets the iPhone app icon badge to the server's unread notification count. Runs whenever the app
 * comes to the foreground and after notifications are read, so the icon is right even when the
 * server's badge-only push is late or never arrives.
 */
export async function syncAppBadge(): Promise<void> {
  try {
    const { data } = await notificationService.unreadCount();
    await setAppBadgeCount(data.count);
  } catch {
    // offline / logged out: keep the current badge
  }
}
