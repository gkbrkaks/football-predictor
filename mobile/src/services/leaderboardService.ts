import { api } from './api';
import type { LeaderboardEntry } from '../types';

export const leaderboardService = {
  list: () => api.get<LeaderboardEntry[]>('/leaderboard'),
};
