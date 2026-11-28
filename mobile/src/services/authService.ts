import { api, clearSession } from './api';
import type { AuthResponse, User } from '../types';

export const authService = {
  register: (username: string, email: string, password: string, ageConfirmed: boolean) =>
    api.post<AuthResponse>('/auth/register', { username, email, password, ageConfirmed }),
  login: (email: string, password: string) =>
    api.post<AuthResponse>('/auth/login', { email, password }),
  me: () => api.get<User>('/auth/me'),
  logout: () => clearSession(),
};
