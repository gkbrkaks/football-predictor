import { api } from './api';
import type { Friend } from '../types';

export const friendshipService = {
  list: () => api.get<Friend[]>('/friends'),
  sendRequest: (userId: number) => api.post<Friend>('/friends/request', { userId }),
  accept: (friendshipId: number) => api.post<Friend>(`/friends/${friendshipId}/accept`),
};
