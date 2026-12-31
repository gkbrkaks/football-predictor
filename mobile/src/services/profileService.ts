import { api } from './api';
import type { MarketStats, ProfileMe } from '../types';

export const profileService = {
  getMe: () => api.get<ProfileMe>('/profile/me'),
  getMarketStats: () => api.get<MarketStats>('/profile/me/market-stats'),
  updateSearchable: (searchableByCode: boolean) =>
    api.patch<ProfileMe>('/profile/searchable', { searchableByCode }),
  changeUsername: (username: string) => api.patch<ProfileMe>('/profile/username', { username }),
};
