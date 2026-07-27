import { api } from './api';
import type { HomeSummary } from '../types';

export const homeService = {
  getSummary: () => api.get<HomeSummary>('/home/summary'),
};
