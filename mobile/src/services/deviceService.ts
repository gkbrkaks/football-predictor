import { api } from './api';

export interface NotificationSettings {
  coupons: boolean;
  credits: boolean;
  friends: boolean;
  leagues: boolean;
}

export const deviceService = {
  register: (token: string, platform: 'IOS' | 'ANDROID') => api.post<void>('/devices', { token, platform }),
  unregister: (token: string) => api.post<void>('/devices/unregister', { token }),
  settings: () => api.get<NotificationSettings>('/profile/notification-settings'),
  updateSettings: (s: NotificationSettings) => api.put<NotificationSettings>('/profile/notification-settings', s),
};
