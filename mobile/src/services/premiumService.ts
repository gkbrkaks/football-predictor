import { api } from './api';
import type { PremiumProducts, PremiumStatus } from '../types';

export const premiumService = {
  status: () => api.get<PremiumStatus>('/premium/status'),
  products: () => api.get<PremiumProducts>('/premium/products'),
  verifyApple: (transactionId: string) =>
    api.post<PremiumStatus>('/premium/apple/verify', { transactionId }),
  verifyGoogle: (productId: string, purchaseToken: string) =>
    api.post<PremiumStatus>('/premium/google/verify', { productId, purchaseToken }),
};
