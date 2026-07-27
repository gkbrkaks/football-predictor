import { api } from './api';
import type { LeaderboardEntry, LeaderboardMe, PeriodType } from '../types';

export const rankingService = {
  global: (period: PeriodType = 'ALL_TIME', periodKey?: string) =>
    api.get<LeaderboardEntry[]>('/rankings/global', { params: { period, periodKey } }),

  globalMe: (period: PeriodType = 'ALL_TIME', periodKey?: string) =>
    api.get<LeaderboardMe>('/rankings/global/me', { params: { period, periodKey } }),

  private: (leagueId: number, period: PeriodType = 'ALL_TIME', periodKey?: string) =>
    api.get<LeaderboardEntry[]>(`/rankings/private/${leagueId}`, { params: { period, periodKey } }),

  privateMe: (leagueId: number, period: PeriodType = 'ALL_TIME', periodKey?: string) =>
    api.get<LeaderboardMe>(`/rankings/private/${leagueId}/me`, { params: { period, periodKey } }),

  public: (leagueId: number, period: PeriodType = 'ALL_TIME', periodKey?: string) =>
    api.get<LeaderboardEntry[]>(`/rankings/public/${leagueId}`, { params: { period, periodKey } }),

  publicMe: (leagueId: number, period: PeriodType = 'ALL_TIME', periodKey?: string) =>
    api.get<LeaderboardMe>(`/rankings/public/${leagueId}/me`, { params: { period, periodKey } }),
};
