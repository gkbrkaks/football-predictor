import { api } from './api';

export type DemoPhase = 'BETTING' | 'WAITING_RESULTS' | 'SHOWING_RESULTS';

export interface DemoStatus {
  enabled: boolean;
  phase: DemoPhase;
  transitionAt: string | null;
  secondsRemaining: number;
  message: string;
}

export const demoService = {
  status: () => api.get<DemoStatus>('/demo/status'),
};
