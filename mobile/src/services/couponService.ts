import { api } from './api';
import type { Coupon, CouponSubmitRequest } from '../types';

export const couponService = {
  submitGlobal: (request: CouponSubmitRequest) =>
    api.post<Coupon>('/coupons/global', request),

  submitPrivate: (leagueId: number, request: CouponSubmitRequest) =>
    api.post<Coupon>(`/coupons/private/${leagueId}`, request),

  submitPublic: (leagueId: number, request: CouponSubmitRequest) =>
    api.post<Coupon>(`/coupons/public/${leagueId}`, request),

  history: () => api.get<Coupon[]>('/coupons/history'),
};
