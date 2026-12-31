import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { Platform } from 'react-native';
import {
  ErrorCode,
  endConnection,
  fetchProducts,
  finishTransaction,
  getAvailablePurchases,
  initConnection,
  purchaseErrorListener,
  purchaseUpdatedListener,
  requestPurchase,
  type Purchase,
  type ProductSubscription,
  type SubscriptionOffer,
  type SubscriptionPeriod,
} from 'expo-iap';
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
  raw: ProductSubscription;
}

function periodDays(period?: SubscriptionPeriod | null, count?: number | null): number | undefined {
  if (!period) return undefined;
  const per = period.unit === 'day' ? 1 : period.unit === 'week' ? 7 : period.unit === 'month' ? 30 : period.unit === 'year' ? 365 : 0;
  const days = per * (period.value || 1) * (count || 1);
  return days > 0 ? days : undefined;
}

/** Android: "P1W" style billing periods. */
function isoDays(period?: string): number | undefined {
  const m = period?.match(/^P(\d+)([DWMY])$/);
  if (!m) return undefined;
  const n = Number(m[1]);
  return m[2] === 'D' ? n : m[2] === 'W' ? n * 7 : m[2] === 'M' ? n * 30 : n * 365;
}

function isFreeTrial(o: SubscriptionOffer): boolean {
  if (o.paymentMode === 'free-trial') return true;
  return !!o.pricingPhasesAndroid?.pricingPhaseList.some((p) => p.priceAmountMicros === '0');
}

/** Trial days + which offer to buy. Prefers the store's free-trial offer when present. */
function trialOf(raw: ProductSubscription): { trialDays?: number; offerToken?: string } {
  const offers = raw.subscriptionOffers ?? [];
  if (raw.platform === 'android') {
    const trial = offers.find((o) => isFreeTrial(o) && o.offerTokenAndroid);
    if (trial) {
      const free = trial.pricingPhasesAndroid?.pricingPhaseList.find((p) => p.priceAmountMicros === '0');
      return {
        trialDays: isoDays(free?.billingPeriod) ?? periodDays(trial.period, trial.periodCount),
        offerToken: trial.offerTokenAndroid ?? undefined,
      };
    }
    // no trial: the base plan offer (the one without pricing discounts), else the first
    const base = offers.find((o) => o.offerTokenAndroid && (o.pricingPhasesAndroid?.pricingPhaseList.length ?? 0) <= 1);
    return { offerToken: (base ?? offers.find((o) => o.offerTokenAndroid))?.offerTokenAndroid ?? undefined };
  }
  const trial = offers.find((o) => o.type === 'introductory' && isFreeTrial(o));
  if (trial) return { trialDays: periodDays(trial.period, trial.periodCount ?? trial.numberOfPeriodsIOS) };
  if (raw.introductoryPricePaymentModeIOS === 'free-trial') {
    const n = Number(raw.introductoryPriceNumberOfPeriodsIOS ?? '1') || 1;
    const unit = raw.introductoryPriceSubscriptionPeriodIOS;
    const perUnit = unit === 'week' ? 7 : unit === 'month' ? 30 : unit === 'year' ? 365 : 1;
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

const GUEST_PREMIUM: PremiumContextValue = {
  status: null, plans: [], storeAvailable: false, loading: false, purchasing: false, error: null,
  refresh: async () => null, loadPlans: async () => undefined, purchase: async () => undefined, restore: async () => 0,
};

const IS_IOS = Platform.OS === 'ios';
const IS_NATIVE = Platform.OS === 'ios' || Platform.OS === 'android';

function periodOf(productId: string, raw: ProductSubscription): 'MONTHLY' | 'YEARLY' {
  if (raw.platform === 'ios' && raw.subscriptionPeriodUnitIOS === 'year') return 'YEARLY';
  if (raw.platform === 'android') {
    const phases = raw.subscriptionOffers?.[0]?.pricingPhasesAndroid?.pricingPhaseList;
    if (phases?.slice(-1)[0]?.billingPeriod === 'P1Y') return 'YEARLY';
  }
  return /year|annual|yil/i.test(productId) ? 'YEARLY' : 'MONTHLY';
}

function priceOf(raw: ProductSubscription): string {
  if (raw.platform === 'android') {
    // last phase = the recurring price (earlier phases are trials / intro offers)
    const phases = raw.subscriptionOffers?.[0]?.pricingPhasesAndroid?.pricingPhaseList;
    const recurring = phases?.slice(-1)[0]?.formattedPrice;
    if (recurring) return recurring;
  }
  return raw.displayPrice;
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
    async (purchase: Purchase) => {
      if (IS_IOS) {
        const transactionId = (purchase as { transactionId?: string | null }).transactionId ?? purchase.id;
        if (!transactionId) return;
        await premiumService.verifyApple(transactionId);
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
        const connected = await initConnection();
        if (!active || !connected) return;
        setStoreAvailable(true);
        updateSub = purchaseUpdatedListener(async (purchase: Purchase) => {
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
          if (e.code !== ErrorCode.UserCancelled) setError(e.message);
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
      const products = ((await fetchProducts({ skus: ids, type: 'subs' })) ?? []) as ProductSubscription[];
      setPlans(
        products
          .map((raw) => ({
            productId: raw.id,
            title: raw.title || raw.id,
            price: priceOf(raw),
            period: periodOf(raw.id, raw),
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
          await requestPurchase({ type: 'subs', request: { apple: { sku: productId, appAccountToken: accountToken } } });
        } else {
          if (!plan?.offerToken) throw new Error('Abonelik teklifi bulunamadı');
          await requestPurchase({
            type: 'subs',
            request: {
              google: {
                skus: [productId],
                subscriptionOffers: [{ sku: productId, offerToken: plan.offerToken }],
                obfuscatedAccountId: accountToken,
              },
            },
          });
        }
        // result arrives through purchaseUpdatedListener
      } catch (e) {
        setPurchasing(false);
        const code = (e as { code?: string }).code;
        if (code !== ErrorCode.UserCancelled) setError(extractError(e));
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
  // guests have no provider: nothing is premium, nothing can be bought
  return ctx ?? GUEST_PREMIUM;
}
