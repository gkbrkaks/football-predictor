export function extractError(e: unknown): string {
  const err = e as {
    response?: { status?: number; data?: { error?: string; message?: string } };
    message?: string;
  };
  if (err.response?.data?.error) return err.response.data.error;
  if (err.response?.data?.message) return err.response.data.message;
  if (err.response?.status === 401) return 'Oturum geçersiz. Tekrar giriş yap.';
  if (err.response?.status === 403) return 'Bu işlem için yetkin yok.';
  if (err.message === 'Network Error') return "Backend'e bağlanılamıyor.";
  return err.message ?? 'Bilinmeyen hata';
}

/** Backend refused because the free plan limit was reached (show the premium paywall). */
export function isPremiumRequired(e: unknown): boolean {
  const err = e as { response?: { data?: { code?: string } } };
  return err.response?.data?.code === 'PREMIUM_REQUIRED';
}
