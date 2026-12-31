import { api, clearSession } from './api';
import type { AuthResponse, User } from '../types';

export const authService = {
  register: (username: string, email: string, password: string, ageConfirmed: boolean, termsAccepted: boolean) =>
    api.post<AuthResponse>('/auth/register', { username, email, password, ageConfirmed, termsAccepted }),
  login: (email: string, password: string) =>
    api.post<AuthResponse>('/auth/login', { email, password }),
  me: () => api.get<User>('/auth/me'),
  google: (idToken: string) => api.post<AuthResponse>('/auth/google', { idToken }),
  googleComplete: (signupToken: string, username: string, accepted: boolean) =>
    api.post<AuthResponse>('/auth/google/complete', {
      signupToken, username, ageConfirmed: accepted, termsAccepted: accepted,
    }),
  usernameAvailable: (username: string) =>
    api.get<{ valid: boolean; available: boolean }>('/auth/username-available', { params: { username } }),
  /** Always succeeds (does not reveal whether the e-mail has an account). */
  forgotPassword: (email: string) => api.post<void>('/auth/password/forgot', { email }),
  resetPassword: (email: string, code: string, newPassword: string) =>
    api.post<void>('/auth/password/reset', { email, code, newPassword }),
  logout: () => clearSession(),
};
