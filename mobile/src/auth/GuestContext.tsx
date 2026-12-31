import { createContext, useCallback, useContext, useMemo, useRef, useState, type ReactNode } from 'react';
import { AccountSheet } from '../components/auth/AccountSheet';
import type { GooglePendingSignup } from './googleAuth';

/** Why the sign-up sheet opened; picks its headline. */
export type AccountReason = 'pick' | 'coupon' | 'league' | 'social' | 'profile' | 'generic';
export type AuthMode = 'login' | 'register' | 'forgot';

interface GuestContextValue {
  isGuest: boolean;
  /** Opens the sign-up sheet. With once: only the first time this session (e.g. the first odds tap). */
  requireAccount: (reason?: AccountReason, options?: { once?: boolean }) => void;
  openAuth: (mode: AuthMode) => void;
}

const GuestContext = createContext<GuestContextValue>({
  isGuest: false,
  requireAccount: () => undefined,
  openAuth: () => undefined,
});

export function useGuest() {
  return useContext(GuestContext);
}

/** Wraps the app while nobody is signed in: everything is visible, actions open the sign-up sheet. */
export function GuestProvider({
  children,
  onSignedIn,
  onOpenAuth,
  onGooglePending,
}: {
  children: ReactNode;
  onSignedIn: () => void;
  onOpenAuth: (mode: AuthMode) => void;
  onGooglePending: (pending: GooglePendingSignup) => void;
}) {
  const [reason, setReason] = useState<AccountReason | null>(null);
  const shown = useRef(new Set<AccountReason>());

  const requireAccount = useCallback((r: AccountReason = 'generic', options?: { once?: boolean }) => {
    if (options?.once && shown.current.has(r)) return;
    shown.current.add(r);
    setReason(r);
  }, []);

  const openAuth = useCallback((mode: AuthMode) => {
    setReason(null);
    onOpenAuth(mode);
  }, [onOpenAuth]);

  const value = useMemo(() => ({ isGuest: true, requireAccount, openAuth }), [requireAccount, openAuth]);

  return (
    <GuestContext.Provider value={value}>
      {children}
      <AccountSheet
        reason={reason}
        onClose={() => setReason(null)}
        onSignedIn={() => { setReason(null); onSignedIn(); }}
        onGooglePending={(p) => { setReason(null); onGooglePending(p); }}
        onRegister={() => openAuth('register')}
        onLogin={() => openAuth('login')}
      />
    </GuestContext.Provider>
  );
}
