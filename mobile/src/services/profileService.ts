import { api } from './api';
import type { ProfileMe } from '../types';

export const profileService = {
  getMe: () => api.get<ProfileMe>('/profile/me'),
  updateSearchable: (searchableByCode: boolean) =>
    api.patch<ProfileMe>('/profile/searchable', { searchableByCode }),
};
