import { api } from './api';

export const accountService = {
  /** Deletes the account immediately and permanently. */
  delete: (password: string) => api.post<void>('/account/delete', { password }),
};
