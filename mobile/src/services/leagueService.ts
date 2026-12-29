import { api } from './api';
import type { League, LeagueMember, LeagueType } from '../types';

export const leagueService = {
  list: () => api.get<League[]>('/leagues'),
  listPublic: () => api.get<League[]>('/leagues/public'),
  get: (id: number) => api.get<League>(`/leagues/${id}`),
  getMembers: (id: number) => api.get<LeagueMember[]>(`/leagues/${id}/members`),
  create: (name: string, leagueType: LeagueType, description?: string) =>
    api.post<League>('/leagues', { name, leagueType, description }),
  join: (inviteCode: string) => api.post<League>('/leagues/join', { inviteCode }),
  joinPublic: (leagueId: number) => api.post<League>(`/leagues/${leagueId}/join`),
  createPrivate: (name: string, description?: string) =>
    api.post<League>('/leagues/private/create', { name, description, leagueType: 'PRIVATE' }),
  joinPrivate: (inviteCode: string) =>
    api.post<League>('/leagues/private/join', { inviteCode }),
  getMyPrivate: () => api.get<League>('/leagues/private/my'),
  /** Free plan over the limit: keep this league active (others become read-only). */
  activate: (leagueId: number) => api.post<League>(`/leagues/${leagueId}/activate`),
  leave: (leagueId: number) => api.post<void>(`/leagues/${leagueId}/leave`),
  removeMember: (leagueId: number, userId: number) =>
    api.delete<void>(`/leagues/${leagueId}/members/${userId}`),
};
