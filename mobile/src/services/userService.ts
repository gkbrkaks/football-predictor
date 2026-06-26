import { api } from './api';
import type { UserProfile, UserStats, Prediction } from '../types';

export const userService = {
  getProfile: () => api.get<UserProfile>('/users/me'),
  getStats: () => api.get<UserStats>('/users/me/stats'),
  getPredictionHistory: () => api.get<Prediction[]>('/users/me/predictions'),
};
