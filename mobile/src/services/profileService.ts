import { api } from './api';
import type { MarketStats, ProfileMe } from '../types';

export const profileService = {
  getMe: () => api.get<ProfileMe>('/profile/me'),
  getMarketStats: () => api.get<MarketStats>('/profile/me/market-stats'),
  updateSearchable: (searchableByCode: boolean) =>
    api.patch<ProfileMe>('/profile/searchable', { searchableByCode }),
};
