import { translate } from '../i18n/LocaleContext';

export function extractError(e: unknown): string {
  const err = e as {
    response?: { status?: number; data?: { error?: string; message?: string } };
    message?: string;
  };
  if (err.response?.data?.error) return err.response.data.error;
  if (err.response?.data?.message) return err.response.data.message;
  if (err.response?.status === 401) return translate('errors.sessionExpired');
  if (err.response?.status === 403) return translate('errors.forbidden');
  if (err.message === 'Network Error') return translate('auth.networkError');
  return err.message ?? translate('errors.unknown');
}

/** Backend refused because the free plan limit was reached (show the premium paywall). */
export function isPremiumRequired(e: unknown): boolean {
  const err = e as { response?: { data?: { code?: string } } };
  return err.response?.data?.code === 'PREMIUM_REQUIRED';
}

/**
 * Sign-in / sign-up failure as the user should see it: wrong credentials, too many attempts,
 * no connection, a server error or an unexpected app error are told apart (they used to share one message).
 */
export function authErrorMessage(
  e: unknown,
  credentialsMessage: string,
  t: (key: string, params?: Record<string, string | number>) => string
): string {
  const err = e as { response?: { status?: number; data?: { error?: string } }; request?: unknown; message?: string };
  const status = err.response?.status;
  if (status === 401 || status === 403) return credentialsMessage;
  if (status === 429) return err.response?.data?.error ?? t('auth.tooManyAttempts');
  if (status != null) return t('auth.serverError', { status });
  if (err.request != null || err.message === 'Network Error') return t('auth.networkError');
  return t('auth.unexpectedError', { message: err.message ?? String(e) });
}
