import { api } from './api';

export interface NotificationSettings {
  coupons: boolean;
  credits: boolean;
  friends: boolean;
  leagues: boolean;
  /** Premium: coupons of followed players. */
  following?: boolean;
}

export const deviceService = {
  /** silentBadge: this build ignores a push without title/body, so badge-only pushes are safe. */
  register: (token: string, platform: 'IOS' | 'ANDROID') =>
    api.post<void>('/devices', { token, platform, silentBadge: true }),
  unregister: (token: string) => api.post<void>('/devices/unregister', { token }),
  settings: () => api.get<NotificationSettings>('/profile/notification-settings'),
  updateSettings: (s: NotificationSettings) => api.put<NotificationSettings>('/profile/notification-settings', s),
};
