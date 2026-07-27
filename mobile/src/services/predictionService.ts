import { api } from './api';
import type { BatchSubmitResponse, Prediction, PredictionPick } from '../types';

export interface PredictionInput {
  matchId: number;
  pick: PredictionPick;
  predictedHomeScore?: number;
  predictedAwayScore?: number;
  stakeAmount?: number;
}

export const predictionService = {
  mine: () => api.get<Prediction[]>('/predictions/me'),
  submit: (input: PredictionInput) => api.post<Prediction>('/predictions', input),
  submitBatch: (predictions: PredictionInput[], stakeAmount: number) =>
    api.post<BatchSubmitResponse>('/predictions/submit', { predictions, stakeAmount }),
};
