import { api } from './api';

export const accountService = {
  /** Marks the one-time "no real money" info screen as read. */
  acceptDisclaimer: () => api.post<void>('/account/disclaimer'),
  /** Deletes the account immediately and permanently. */
  delete: (password: string) => api.post<void>('/account/delete', { password }),
};
