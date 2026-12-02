import * as SecureStore from 'expo-secure-store';

/**
 * "Getting started" checklist state, per account and per device:
 * - 'active'    : the account just finished the first-run tour on this device (new users only)
 * - 'dismissed' : the user hid the checklist or completed it
 * Accounts that never saw the new tour (existing users) have no value and never see the checklist.
 */
export type ChecklistState = 'active' | 'dismissed';

const key = (userId: number) => `onboardingChecklist_${userId}`;

export async function getChecklistState(userId: number): Promise<ChecklistState | null> {
  const v = await SecureStore.getItemAsync(key(userId)).catch(() => null);
  return v === 'active' || v === 'dismissed' ? v : null;
}

export async function setChecklistState(userId: number, state: ChecklistState): Promise<void> {
  await SecureStore.setItemAsync(key(userId), state).catch(() => undefined);
}
