import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { Platform } from 'react-native';
import {
  endConnection,
  finishTransaction,
  flushFailedPurchasesCachedAsPendingAndroid,
  getAvailablePurchases,
  getSubscriptions,
  initConnection,
  purchaseErrorListener,
  purchaseUpdatedListener,
  requestSubscription,
  setup,
  type Purchase,
  type Subscription,
  type SubscriptionPurchase,
} from 'react-native-iap';
import { premiumService } from '../services/premiumService';
import type { PremiumStatus } from '../types';
import { extractError } from '../utils/errors';

/** A store product ready to show on the paywall. */
export interface PremiumPlan {
  productId: string;
  title: string;
  price: string;
  period: 'MONTHLY' | 'YEARLY';
  /** Free trial length offered by the store for this plan (Android: only if the user is eligible). */
  trialDays?: number;
  /** Android: offer token to buy (the trial offer when there is one). */
  offerToken?: string;
  raw: Subscription;
}

type AndroidOffer = {
  offerToken: string;
  offerId: string | null;
  pricingPhases: { pricingPhaseList: { priceAmountMicros: string; billingPeriod: string }[] };
};

function isoDays(period?: string): number | undefined {
  const m = period?.match(/^P(\d+)([DWMY])$/);
  if (!m) return undefined;
  const n = Number(m[1]);
  return m[2] === 'D' ? n : m[2] === 'W' ? n * 7 : m[2] === 'M' ? n * 30 : n * 365;
}

/** Trial days + which offer to buy. Prefers the store's free-trial offer when present. */
function trialOf(raw: Subscription): { trialDays?: number; offerToken?: string } {
  const offers = (raw as { subscriptionOfferDetails?: AndroidOffer[] }).subscriptionOfferDetails;
  if (offers?.length) {
    for (const offer of offers) {
      const free = offer.pricingPhases.pricingPhaseList.find((p) => p.priceAmountMicros === '0');
      if (free) return { trialDays: isoDays(free.billingPeriod), offerToken: offer.offerToken };
    }
    // no trial: the base plan offer (no offerId)
    return { offerToken: (offers.find((o) => !o.offerId) ?? offers[0]).offerToken };
  }
  const ios = raw as {
    introductoryPricePaymentModeIOS?: string;
    introductoryPriceNumberOfPeriodsIOS?: string;
    introductoryPriceSubscriptionPeriodIOS?: string;
  };
  if (ios.introductoryPricePaymentModeIOS === 'FREETRIAL') {
    const n = Number(ios.introductoryPriceNumberOfPeriodsIOS ?? '1') || 1;
    const unit = ios.introductoryPriceSubscriptionPeriodIOS;
    const perUnit = unit === 'WEEK' ? 7 : unit === 'MONTH' ? 30 : unit === 'YEAR' ? 365 : 1;
    return { trialDays: n * perUnit };
  }
  return {};
}

interface PremiumContextValue {
  status: PremiumStatus | null;
  plans: PremiumPlan[];
  /** false in Expo Go / web / when the store connection failed: purchases are not possible. */
  storeAvailable: boolean;
  loading: boolean;
  purchasing: boolean;
  error: string | null;
  refresh: () => Promise<PremiumStatus | null>;
  loadPlans: () => Promise<void>;
  purchase: (productId: string) => Promise<void>;
  restore: () => Promise<number>;
}

const PremiumContext = createContext<PremiumContextValue | null>(null);

const IS_IOS = Platform.OS === 'ios';
const IS_NATIVE = Platform.OS === 'ios' || Platform.OS === 'android';

function periodOf(productId: string, raw: Subscription): 'MONTHLY' | 'YEARLY' {
  const android = raw as { subscriptionOfferDetails?: { pricingPhases: { pricingPhaseList: { billingPeriod: string }[] } }[] };
  const billing = android.subscriptionOfferDetails?.[0]?.pricingPhases?.pricingPhaseList?.slice(-1)[0]?.billingPeriod;
  const ios = (raw as { subscriptionPeriodUnitIOS?: string }).subscriptionPeriodUnitIOS;
  if (billing === 'P1Y' || ios === 'YEAR' || /year|annual|yil/i.test(productId)) return 'YEARLY';
  return 'MONTHLY';
}

function priceOf(raw: Subscription): string {
  const android = raw as { subscriptionOfferDetails?: { pricingPhases: { pricingPhaseList: { formattedPrice: string }[] } }[] };
  const phases = android.subscriptionOfferDetails?.[0]?.pricingPhases?.pricingPhaseList;
  // last phase = the recurring price (earlier phases are trials / intro offers)
  return phases?.slice(-1)[0]?.formattedPrice ?? (raw as { localizedPrice?: string }).localizedPrice ?? '';
}

/**
 * Premium membership state + store purchases. The server decides whether the user is premium:
 * every purchase is sent to the backend, which verifies it with Apple / Google, and the
 * transaction is only finished after the backend accepted it (otherwise the store redelivers it).
 */
export function PremiumProvider({ children }: { children: ReactNode }) {
  const [status, setStatus] = useState<PremiumStatus | null>(null);
  const [plans, setPlans] = useState<PremiumPlan[]>([]);
  const [productIds, setProductIds] = useState<string[]>([]);
  const [storeAvailable, setStoreAvailable] = useState(false);
  const [loading, setLoading] = useState(true);
  const [purchasing, setPurchasing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const statusRef = useRef<PremiumStatus | null>(null);

  const refresh = useCallback(async () => {
    try {
      const { data } = await premiumService.status();
      statusRef.current = data;
      setStatus(data);
      return data;
    } catch {
      return statusRef.current;
    } finally {
      setLoading(false);
    }
  }, []);

  /** Sends a store purchase to the backend; finishes it only when the backend accepted it. */
  const deliver = useCallback(
    async (purchase: Purchase | SubscriptionPurchase) => {
      if (IS_IOS) {
        if (!purchase.transactionId) return;
        await premiumService.verifyApple(purchase.transactionId);
      } else {
        if (!purchase.purchaseToken) return;
        await premiumService.verifyGoogle(purchase.productId, purchase.purchaseToken);
      }
      await finishTransaction({ purchase, isConsumable: false }).catch(() => undefined);
      await refresh();
    },
    [refresh]
  );

  // Store connection + listeners for the whole logged-in session.
  useEffect(() => {
    refresh();
    if (!IS_NATIVE) return;
    let active = true;
    let updateSub: { remove: () => void } | null = null;
    let errorSub: { remove: () => void } | null = null;

    (async () => {
      try {
        if (IS_IOS) setup({ storekitMode: 'STOREKIT2_MODE' });
        await initConnection();
        if (!IS_IOS) await flushFailedPurchasesCachedAsPendingAndroid().catch(() => undefined);
        if (!active) return;
        setStoreAvailable(true);
        updateSub = purchaseUpdatedListener(async (purchase) => {
          try {
            setError(null);
            await deliver(purchase);
          } catch (e) {
            // not finished on purpose: the store hands the purchase over again on the next launch
            setError(extractError(e));
          } finally {
            setPurchasing(false);
          }
        });
        errorSub = purchaseErrorListener((e) => {
          setPurchasing(false);
          if (e.code !== 'E_USER_CANCELLED') setError(e.message);
        });
      } catch {
        // Expo Go / simulator without StoreKit config / Play services missing
        setStoreAvailable(false);
      }
    })();

    return () => {
      active = false;
      updateSub?.remove();
      errorSub?.remove();
      endConnection().catch(() => undefined);
    };
  }, [deliver, refresh]);

  const loadPlans = useCallback(async () => {
    try {
      const { data } = await premiumService.products();
      const ids = IS_IOS ? data.apple : data.google;
      setProductIds(ids);
      if (!storeAvailable || ids.length === 0) return;
      const products = await getSubscriptions({ skus: ids });
      setPlans(
        products
          .map((raw) => ({
            productId: raw.productId,
            title: (raw as { title?: string }).title ?? raw.productId,
            price: priceOf(raw),
            period: periodOf(raw.productId, raw),
            ...trialOf(raw),
            raw,
          }))
          .sort((a, b) => (a.period === b.period ? 0 : a.period === 'MONTHLY' ? -1 : 1))
      );
    } catch (e) {
      setError(extractError(e));
    }
  }, [storeAvailable]);

  const purchase = useCallback(
    async (productId: string) => {
      setError(null);
      const current = statusRef.current ?? (await refresh());
      const accountToken = current?.accountToken;
      const plan = plans.find((p) => p.productId === productId);
      setPurchasing(true);
      try {
        if (IS_IOS) {
          await requestSubscription({ sku: productId, appAccountToken: accountToken });
        } else {
          if (!plan?.offerToken) throw new Error('Abonelik teklifi bulunamadı');
          await requestSubscription({
            subscriptionOffers: [{ sku: productId, offerToken: plan.offerToken }],
            obfuscatedAccountIdAndroid: accountToken,
          });
        }
        // result arrives through purchaseUpdatedListener
      } catch (e) {
        setPurchasing(false);
        const code = (e as { code?: string }).code;
        if (code !== 'E_USER_CANCELLED') setError(extractError(e));
      }
    },
    [plans, refresh]
  );

  /** Re-sends the store's current purchases to the backend (new phone, reinstall, other account). */
  const restore = useCallback(async () => {
    setError(null);
    let restored = 0;
    try {
      const purchases = await getAvailablePurchases();
      for (const p of purchases) {
        if (productIds.length > 0 && !productIds.includes(p.productId)) continue;
        try {
          await deliver(p);
          restored++;
        } catch (e) {
          setError(extractError(e));
        }
      }
    } catch (e) {
      setError(extractError(e));
    }
    await refresh();
    return restored;
  }, [deliver, productIds, refresh]);

  const value = useMemo(
    () => ({ status, plans, storeAvailable, loading, purchasing, error, refresh, loadPlans, purchase, restore }),
    [status, plans, storeAvailable, loading, purchasing, error, refresh, loadPlans, purchase, restore]
  );

  return <PremiumContext.Provider value={value}>{children}</PremiumContext.Provider>;
}

export function usePremium() {
  const ctx = useContext(PremiumContext);
  if (!ctx) throw new Error('usePremium must be used inside PremiumProvider');
  return ctx;
}
