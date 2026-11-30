import { api } from './api';
import type { ProfileMe } from '../types';

export const profileService = {
  getMe: () => api.get<ProfileMe>('/profile/me'),
  updateShareCoupons: (shareCoupons: boolean) =>
    api.patch<ProfileMe>('/profile/share-coupons', { shareCoupons }),
  updateSearchable: (searchableByCode: boolean) =>
    api.patch<ProfileMe>('/profile/searchable', { searchableByCode }),
};
