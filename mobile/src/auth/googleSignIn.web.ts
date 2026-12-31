import { GOOGLE_WEB_CLIENT_ID } from '../config';

/** In the browser the official Google button (GoogleButton.web.tsx) returns the ID token itself. */
export const googleSignInAvailable = !!GOOGLE_WEB_CLIENT_ID;

export async function getGoogleIdToken(): Promise<string | null> {
  return null;
}
