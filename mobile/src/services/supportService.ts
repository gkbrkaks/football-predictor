import { Platform } from 'react-native';
import appJson from '../../app.json';
import { api } from './api';

export type SupportCategory = 'BUG' | 'PREMIUM' | 'IDEA' | 'ACCOUNT' | 'OTHER';

export const supportService = {
  send: (category: SupportCategory, message: string) =>
    api.post('/support', {
      category,
      message,
      appVersion: appJson.expo.version,
      platform: Platform.OS,
    }),
};
