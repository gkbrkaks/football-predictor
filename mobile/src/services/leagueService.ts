import { api } from './api';
import type { League, LeagueMember, LeagueType } from '../types';

export const leagueService = {
  list: () => api.get<League[]>('/leagues'),
  get: (id: number) => api.get<League>(`/leagues/${id}`),
  getMembers: (id: number) => api.get<LeagueMember[]>(`/leagues/${id}/members`),
  create: (name: string, leagueType: LeagueType, description?: string) =>
    api.post<League>('/leagues', { name, leagueType, description }),
  join: (inviteCode: string) => api.post<League>('/leagues/join', { inviteCode }),
};
