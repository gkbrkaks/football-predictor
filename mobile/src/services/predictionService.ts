import { api } from './api';
import type { Prediction, PredictionPick } from '../types';

export interface BatchSubmitResponse {
  submittedCount: number;
  predictions: Prediction[];
}

export const predictionService = {
  mine: () => api.get<Prediction[]>('/predictions/me'),
  submit: (matchId: number, pick: PredictionPick) =>
    api.post('/predictions', { matchId, pick }),
  submitBatch: (predictions: { matchId: number; pick: PredictionPick }[]) =>
    api.post<BatchSubmitResponse>('/predictions/submit', { predictions }),
};
