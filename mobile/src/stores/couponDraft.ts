import { useSyncExternalStore } from 'react';
import type { CouponContext, CouponSelectionInput } from '../types';

export interface CouponDraftEntry extends CouponSelectionInput {
  homeTeam: string;
  awayTeam: string;
}

export interface CouponDraftState {
  context: CouponContext;
  leagueId?: number;
  leagueName: string;
  stake: string;
  selections: Record<number, CouponDraftEntry>;
}

const defaultState: CouponDraftState = {
  context: 'GLOBAL',
  leagueName: '',
  stake: '100',
  selections: {},
};

let state: CouponDraftState = { ...defaultState };
const listeners = new Set<() => void>();

function emit() {
  listeners.forEach((listener) => listener());
}

export function getCouponDraftState(): CouponDraftState {
  return state;
}

export function subscribeCouponDraft(listener: () => void): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

export function initCouponDraft(params: {
  context: CouponContext;
  leagueId?: number;
  leagueName: string;
}) {
  state = {
    ...state,
    context: params.context,
    leagueId: params.leagueId,
    leagueName: params.leagueName,
  };
  emit();
}

export function setCouponStake(stake: string) {
  state = { ...state, stake };
  emit();
}

export function upsertCouponSelection(entry: CouponDraftEntry) {
  state = {
    ...state,
    selections: { ...state.selections, [entry.matchId]: entry },
  };
  emit();
}

export function removeCouponSelection(matchId: number) {
  const { [matchId]: _, ...rest } = state.selections;
  state = { ...state, selections: rest };
  emit();
}

export function clearCouponDraft() {
  state = { ...defaultState };
  emit();
}

export function clearCouponSelections() {
  state = { ...state, selections: {} };
  emit();
}

export function useCouponDraft() {
  const snapshot = useSyncExternalStore(
    subscribeCouponDraft,
    getCouponDraftState,
    getCouponDraftState
  );

  const selectionsList = Object.values(snapshot.selections);

  return {
    ...snapshot,
    selectionsList,
    pendingCount: selectionsList.length,
    setStake: setCouponStake,
    upsertSelection: upsertCouponSelection,
    removeSelection: removeCouponSelection,
    clearSelections: clearCouponSelections,
  };
}
