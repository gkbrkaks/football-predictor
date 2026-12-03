import { useEffect, useRef } from 'react';

/**
 * "A wallet changed" signal (a coupon was placed). Screens that show credits (home cards, league
 * detail) reload when it fires, so no screen keeps showing the balance from before the coupon.
 */
const listeners = new Set<() => void>();

export function emitWalletChanged() {
  listeners.forEach((listener) => listener());
}

export function useWalletChanged(callback: () => void) {
  const ref = useRef(callback);
  ref.current = callback;
  useEffect(() => {
    const listener = () => ref.current();
    listeners.add(listener);
    return () => {
      listeners.delete(listener);
    };
  }, []);
}
