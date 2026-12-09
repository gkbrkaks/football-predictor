import { storage } from './storage';

/**
 * "Getting started" checklist state, per account and per device:
 * - 'active'    : the account just finished the first-run tour on this device (new users only)
 * - 'dismissed' : the user hid the checklist or completed it
 * Accounts that never saw the new tour (existing users) have no value and never see the checklist.
 */
export type ChecklistState = 'active' | 'dismissed';

const key = (userId: number) => `onboardingChecklist_${userId}`;

export async function getChecklistState(userId: number): Promise<ChecklistState | null> {
  const v = await storage.getItem(key(userId)).catch(() => null);
  return v === 'active' || v === 'dismissed' ? v : null;
}

export async function setChecklistState(userId: number, state: ChecklistState): Promise<void> {
  await storage.setItem(key(userId), state).catch(() => undefined);
}
