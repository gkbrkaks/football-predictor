import { api } from './api';
import type { CreditStatus, CreditTransaction } from '../types';

export const creditService = {
  getGlobal: () => api.get<CreditStatus>('/credits/global'),
  getPrivate: () => api.get<CreditStatus>('/credits/private'),
  getPublic: () => api.get<CreditStatus>('/credits/public'),
  /** Credits of one specific league (users can be in several private/public leagues). */
  getLeague: (leagueId: number) => api.get<CreditStatus>(`/credits/league/${leagueId}`),
  getTransactions: (page = 0, size = 20) =>
    api.get<{ content: CreditTransaction[] }>(`/credits/transactions?page=${page}&size=${size}`),
  /** @deprecated use getGlobal */
  getStatus: () => api.get<CreditStatus>('/credits/global'),
};
