import { APP_STORE_URL, PLAY_STORE_URL, WEB_APP_URL } from '../config';
import { shareText } from './share';

/**
 * Opens the system share sheet with an invite: short pitch, the user's code (so the friend can
 * find them under "Arkadaş ekle") and both store links.
 */
export async function shareApp(t: (key: string, params?: Record<string, string | number>) => string, userCode?: string | null) {
  const lines = [t('share.message')];
  if (userCode) lines.push('', t('share.code', { code: userCode }));
  const links = [
    APP_STORE_URL && t('share.ios', { url: APP_STORE_URL }),
    PLAY_STORE_URL && t('share.android', { url: PLAY_STORE_URL }),
    t('share.web', { url: WEB_APP_URL }),
  ].filter(Boolean) as string[];
  if (links.length) lines.push('', ...links);
  await shareText(lines.join('\n'), t('share.title'), t('share.copied'));
}
