import { api } from './api';
import type { Season, SeasonReward } from '../types';

export const seasonService = {
  getActive: () => api.get<Season>('/seasons/active'),
  getAll: () => api.get<Season[]>('/seasons'),
  getRewards: (seasonId: number) => api.get<SeasonReward[]>(`/seasons/${seasonId}/rewards`),
};
