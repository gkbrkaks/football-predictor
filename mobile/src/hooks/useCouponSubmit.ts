import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { Alert } from 'react-native';
import { useTranslation } from '../i18n';
import { creditService } from '../services/creditService';
import { couponService } from '../services/couponService';
import { demoService } from '../services/demoService';
import { clearCouponSelections, useCouponDraft } from '../stores/couponDraft';
import type { CouponContext, CreditStatus } from '../types';
import { emitWalletChanged } from '../stores/walletEvents';
import { extractError } from '../utils/errors';
import { askPushAfterCoupon } from '../push/askPush';
import { useGuest } from '../auth/GuestContext';

/** What a guest's coupon shows: the starting balance every new player gets. */
const GUEST_CREDITS: CreditStatus = { credits: 1000, maxCredits: 1000, minStake: 100 };

/**
 * Wallet + submit for the coupon screen of ONE play area. The area comes from the screen (its route
 * params), not from the shared coupon draft: several coupon screens can be mounted at once (Matches
 * tab, home and league stacks), and each must show and spend its own league's credits.
 */
export function useCouponSubmit(scope: { context: CouponContext; leagueId?: number }) {
  const { t } = useTranslation();
  const { context, leagueId } = scope;
  const { stake, selectionsList, pendingCount } = useCouponDraft();
  const { isGuest, requireAccount } = useGuest();
  const [credits, setCredits] = useState<CreditStatus | null>(null);
  const [submitting, setSubmitting] = useState(false);
  /** Only the newest wallet request may set the balance (an older, slower answer is dropped). */
  const requestSeq = useRef(0);

  // another play area: never show the previous area's balance while the new one loads
  useEffect(() => {
    requestSeq.current++;
    setCredits(null);
  }, [context, leagueId]);

  const loadCredits = useCallback(async () => {
    const seq = ++requestSeq.current;
    if (isGuest) {
      setCredits(GUEST_CREDITS);
      return;
    }
    try {
      let res;
      if (context === 'GLOBAL') res = await creditService.getGlobal();
      // a user can be in several private/public leagues: always ask for this league's wallet
      else if (leagueId) res = await creditService.getLeague(leagueId);
      else if (context === 'PRIVATE_LEAGUE') res = await creditService.getPrivate();
      else res = await creditService.getPublic();
      if (seq === requestSeq.current) setCredits(res.data);
    } catch {
      // keep the last known balance on a network hiccup
    }
  }, [context, leagueId, isGuest]);

  const parsedStake = parseInt(stake, 10);
  const minStake = credits?.minStake ?? 100;
  const maxStake = credits?.credits ?? 0;
  const stakeValid =
    credits != null &&
    !Number.isNaN(parsedStake) &&
    parsedStake >= minStake &&
    parsedStake <= maxStake;

  const totalOdds = useMemo(
    () => selectionsList.reduce((product, selection) => product * selection.odds, 1),
    [selectionsList]
  );

  const potentialPoints =
    stakeValid && pendingCount > 0 ? Math.round(parsedStake * totalOdds) : 0;

  const contextLabel =
    context === 'GLOBAL'
      ? t('common.global')
      : context === 'PRIVATE_LEAGUE'
        ? t('common.privateLeague')
        : t('common.publicLeague');

  const submit = useCallback(async () => {
    if (isGuest) {
      requireAccount('coupon');
      return false;
    }
    const demoStatus = await demoService.status().catch(() => null);
    const canBet = !demoStatus?.data.enabled || demoStatus.data.phase === 'BETTING';

    if (!canBet) {
      Alert.alert(t('common.waiting'), demoStatus?.data.message ?? t('matches.cannotPlay'));
      return false;
    }
    if (pendingCount === 0) {
      Alert.alert(t('common.select'), t('matches.selectPrediction'));
      return false;
    }
    if (!stakeValid) {
      Alert.alert(
        t('common.creditError'),
        t('matches.creditRange', { min: minStake, max: maxStake })
      );
      return false;
    }
    if (context !== 'GLOBAL' && !leagueId) {
      Alert.alert(t('common.error'), t('matches.missingLeague'));
      return false;
    }

    setSubmitting(true);
    try {
      const request = {
        stakeAmount: parsedStake,
        selections: selectionsList.map(({ homeTeam, awayTeam, ...selection }) => selection),
      };
      let data: import('../types').Coupon;
      if (context === 'GLOBAL') {
        ({ data } = await couponService.submitGlobal(request));
      } else if (context === 'PRIVATE_LEAGUE') {
        ({ data } = await couponService.submitPrivate(leagueId!, request));
      } else {
        ({ data } = await couponService.submitPublic(leagueId!, request));
      }

      clearCouponSelections();
      if (data.remainingCredits != null) {
        requestSeq.current++; // an in-flight balance request from before the coupon is stale
        setCredits((prev) => (prev ? { ...prev, credits: data.remainingCredits! } : prev));
      }
      emitWalletChanged(); // home cards and league detail reload their balances
      loadCredits().catch(() => undefined);
      Alert.alert(
        t('matches.couponConfirmed'),
        t('matches.couponConfirmedMsg', {
          context: contextLabel,
          count: data.selectionsCount,
          stake: data.stakeAmount,
          remaining: data.remainingCredits ?? '—',
        }),
        // first coupon: the moment the user cares about results, so ask for push permission now
        [{ text: t('common.ok'), onPress: () => { askPushAfterCoupon(t).catch(() => undefined); } }]
      );
      return true;
    } catch (e: unknown) {
      Alert.alert(t('matches.couponFailed'), extractError(e));
      return false;
    } finally {
      setSubmitting(false);
    }
  }, [
    context,
    contextLabel,
    leagueId,
    minStake,
    maxStake,
    parsedStake,
    pendingCount,
    selectionsList,
    stakeValid,
    t,
    loadCredits,
    isGuest,
    requireAccount,
  ]);

  return {
    credits,
    loadCredits,
    submitting,
    submit,
    stakeValid,
    totalOdds,
    potentialPoints,
    parsedStake,
    pendingCount,
    contextLabel,
  };
}
