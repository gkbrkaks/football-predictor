import { authService } from '../services/authService';
import { setSessionToken } from '../services/session';

export interface GooglePendingSignup {
  signupToken: string;
  suggestedUsername: string;
  email: string;
}

/** Sends Google's ID token to the server: either signed in (session stored) or a new account to finish. */
export async function exchangeGoogleToken(idToken: string): Promise<{ signedIn: true } | { signedIn: false; pending: GooglePendingSignup }> {
  const { data } = await authService.google(idToken);
  if (data.token) {
    await setSessionToken(data.token);
    return { signedIn: true };
  }
  return {
    signedIn: false,
    pending: {
      signupToken: data.signupToken ?? '',
      suggestedUsername: data.suggestedUsername ?? '',
      email: data.email ?? '',
    },
  };
}
