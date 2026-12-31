import { Platform } from 'react-native';
import { GoogleSignin, statusCodes } from '@react-native-google-signin/google-signin';
import { GOOGLE_IOS_CLIENT_ID, GOOGLE_WEB_CLIENT_ID } from '../config';

/** Android needs only the web client ID; iOS also needs its own client ID and URL scheme. */
export const googleSignInAvailable =
  !!GOOGLE_WEB_CLIENT_ID && (Platform.OS === 'android' || (Platform.OS === 'ios' && !!GOOGLE_IOS_CLIENT_ID));

let configured = false;

/** Opens Google's account chooser. Returns the ID token, or null when the user closed it. */
export async function getGoogleIdToken(): Promise<string | null> {
  if (!configured) {
    GoogleSignin.configure({
      webClientId: GOOGLE_WEB_CLIENT_ID,
      iosClientId: GOOGLE_IOS_CLIENT_ID || undefined,
    });
    configured = true;
  }
  await GoogleSignin.hasPlayServices({ showPlayServicesUpdateDialog: true });
  // always show the account chooser instead of silently reusing the last account
  await GoogleSignin.signOut().catch(() => undefined);
  try {
    const res = await GoogleSignin.signIn();
    if (res.type !== 'success') return null;
    return res.data.idToken ?? null;
  } catch (e) {
    const code = (e as { code?: string }).code;
    if (code === statusCodes.SIGN_IN_CANCELLED || code === statusCodes.IN_PROGRESS) return null;
    throw e;
  }
}
