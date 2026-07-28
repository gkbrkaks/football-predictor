import { api } from './api';
import type { Match, MatchOdds } from '../types';

export const matchService = {
  list: (status?: string) =>
    api.get<Match[]>('/matches', { params: status ? { status } : {} }),
  get: (id: number) => api.get<Match>(`/matches/${id}`),
  getOdds: (id: number) =>
    api.get<MatchOdds>(`/matches/${id}/odds`, { timeout: 15_000 }),
};
