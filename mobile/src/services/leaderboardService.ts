import { api } from './api';
import type { LeaderboardEntry, LeaderboardMe, PeriodType } from '../types';

export interface LeaderboardParams {
  leagueId?: number;
  period?: PeriodType;
  periodKey?: string;
}

function buildParams(params?: LeaderboardParams) {
  const query: Record<string, string | number> = {};
  if (params?.leagueId != null) query.leagueId = params.leagueId;
  if (params?.period) query.period = params.period;
  if (params?.periodKey) query.periodKey = params.periodKey;
  return query;
}

export const leaderboardService = {
  list: (params?: LeaderboardParams) =>
    api.get<LeaderboardEntry[]>('/leaderboard', { params: buildParams(params) }),
  me: (params?: LeaderboardParams) =>
    api.get<LeaderboardMe>('/leaderboard/me', { params: buildParams(params) }),
};
