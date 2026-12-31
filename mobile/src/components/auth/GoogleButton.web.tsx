import { useEffect, useRef, useState } from 'react';
import { Alert, View } from 'react-native';
import { GOOGLE_WEB_CLIENT_ID } from '../../config';
import { useTranslation } from '../../i18n';
import { getCurrentLocale } from '../../i18n/languages';
import { exchangeGoogleToken } from '../../auth/googleAuth';
import { authErrorMessage } from '../../utils/errors';
import type { GoogleButtonProps } from './GoogleButton';

export const googleSignInAvailable = !!GOOGLE_WEB_CLIENT_ID;

type Gis = {
  accounts: {
    id: {
      initialize: (o: { client_id: string; callback: (r: { credential?: string }) => void; ux_mode?: string }) => void;
      renderButton: (el: HTMLElement, o: Record<string, unknown>) => void;
    };
  };
};

let scriptPromise: Promise<Gis> | null = null;
function loadGis(): Promise<Gis> {
  const w = window as unknown as { google?: Gis };
  if (w.google?.accounts?.id) return Promise.resolve(w.google);
  if (!scriptPromise) {
    scriptPromise = new Promise((resolve, reject) => {
      const s = document.createElement('script');
      s.src = 'https://accounts.google.com/gsi/client';
      s.async = true;
      s.onload = () => (w.google ? resolve(w.google) : reject(new Error('gis')));
      s.onerror = () => { scriptPromise = null; reject(new Error('gis')); };
      document.head.appendChild(s);
    });
  }
  return scriptPromise;
}

/** The official Google button (Google Identity Services) in the web app. */
export function GoogleButton({ onSignedIn, onNeedsProfile }: GoogleButtonProps) {
  const { t } = useTranslation();
  const ref = useRef<unknown>(null);
  const handlers = useRef({ onSignedIn, onNeedsProfile, t });
  handlers.current = { onSignedIn, onNeedsProfile, t };
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    if (!GOOGLE_WEB_CLIENT_ID) return;
    let cancelled = false;
    loadGis()
      .then((google) => {
        const el = ref.current as unknown as HTMLElement | null;
        if (cancelled || !el) return;
        google.accounts.id.initialize({
          client_id: GOOGLE_WEB_CLIENT_ID,
          ux_mode: 'popup',
          callback: async ({ credential }) => {
            if (!credential) return;
            const h = handlers.current;
            try {
              const result = await exchangeGoogleToken(credential);
              if (result.signedIn) h.onSignedIn();
              else h.onNeedsProfile(result.pending);
            } catch (e) {
              Alert.alert(h.t('common.error'), authErrorMessage(e, h.t('google.error'), h.t));
            }
          },
        });
        const width = Math.min(Math.max(el.offsetWidth || 320, 200), 400);
        google.accounts.id.renderButton(el, {
          type: 'standard', theme: 'outline', size: 'large', text: 'continue_with', shape: 'pill',
          logo_alignment: 'center', width, locale: getCurrentLocale(),
        });
      })
      .catch(() => { if (!cancelled) setFailed(true); });
    return () => { cancelled = true; };
  }, []);

  if (!GOOGLE_WEB_CLIENT_ID || failed) return null;
  return <View ref={ref as never} style={{ width: '100%', minHeight: 44, alignItems: 'center' }} />;
}
