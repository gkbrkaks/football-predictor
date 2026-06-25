import { api } from './api';
import type { Match } from '../types';

export const matchService = {
  list: (status?: string) =>
    api.get<Match[]>('/matches', { params: status ? { status } : {} }),
  get: (id: number) => api.get<Match>(`/matches/${id}`),
};
