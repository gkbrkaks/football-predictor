import { api } from './api';
import type {
  Friend,
  FriendProfile,
  FriendRequest,
  HeadToHead,
  FollowedUser,
  PublicStats,
  Coupon,
  UserSearchResult,
} from '../types';

export const friendService = {
  list: (query?: string) =>
    api.get<Friend[]>('/friends', { params: query ? { query } : undefined }),
  recent: () => api.get<Friend[]>('/friends/recent'),
  suggestions: () => api.get<UserSearchResult[]>('/friends/suggestions'),
  getProfile: (userId: number) => api.get<FriendProfile>(`/friends/${userId}/profile`),
  /** Premium only. */
  headToHead: (userId: number) => api.get<HeadToHead>(`/friends/${userId}/head-to-head`),
  /** Premium only. */
  coupons: (userId: number) => api.get<Coupon[]>(`/friends/${userId}/coupons`),
  sendRequest: (payload: { userId?: number; publicUserCode?: string }) =>
    api.post<FriendRequest>('/friends/requests', payload),
  incomingRequests: () => api.get<FriendRequest[]>('/friends/requests/incoming'),
  outgoingRequests: () => api.get<FriendRequest[]>('/friends/requests/outgoing'),
  acceptRequest: (requestId: number) =>
    api.post(`/friends/requests/${requestId}/accept`),
  rejectRequest: (requestId: number) =>
    api.post(`/friends/requests/${requestId}/reject`),
  cancelRequest: (requestId: number) =>
    api.post(`/friends/requests/${requestId}/cancel`),
  removeFriend: (friendUserId: number) => api.delete(`/friends/${friendUserId}`),
  /** Premium: follow up to 5 players (push when they submit a coupon). */
  follows: () => api.get<FollowedUser[]>('/follows'),
  follow: (userId: number) => api.post<FollowedUser[]>(`/users/${userId}/follow`),
  unfollow: (userId: number) => api.delete<FollowedUser[]>(`/users/${userId}/follow`),
  /** Coupon statistics of any player, also your own. */
  publicStats: (userId: number) => api.get<PublicStats>(`/users/${userId}/public-stats`),
  blockUser: (userId: number) => api.post(`/users/${userId}/block`),
  unblockUser: (userId: number) => api.delete(`/users/${userId}/block`),
  searchUsers: (query: string) =>
    api.get<UserSearchResult[]>('/users/search', { params: { query } }),
  getByCode: (publicUserCode: string) =>
    api.get<UserSearchResult>(`/users/code/${encodeURIComponent(publicUserCode)}`),
};
