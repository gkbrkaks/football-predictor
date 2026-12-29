import { getLocales } from 'expo-localization';

/** Languages the app ships with. `name` is how speakers of that language write it (shown in the picker). */
export const LANGUAGES = [
  { code: 'tr', name: 'Türkçe', dateLocale: 'tr-TR' },
  { code: 'en', name: 'English', dateLocale: 'en-US' },
  { code: 'de', name: 'Deutsch', dateLocale: 'de-DE' },
  { code: 'es', name: 'Español', dateLocale: 'es-ES' },
  { code: 'pt', name: 'Português (Brasil)', dateLocale: 'pt-BR' },
  { code: 'fr', name: 'Français', dateLocale: 'fr-FR' },
  { code: 'it', name: 'Italiano', dateLocale: 'it-IT' },
  { code: 'nl', name: 'Nederlands', dateLocale: 'nl-NL' },
  { code: 'ru', name: 'Русский', dateLocale: 'ru-RU' },
  { code: 'az', name: 'Azərbaycan dili', dateLocale: 'az-Latn-AZ' },
] as const;

export type Locale = (typeof LANGUAGES)[number]['code'];

export const FALLBACK_LOCALE: Locale = 'en';

export function isLocale(value: unknown): value is Locale {
  return typeof value === 'string' && LANGUAGES.some((l) => l.code === value);
}

/** Language code of a BCP-47 tag ("tr-TR" -> "tr"), or "" */
function languageOf(tag: string | null | undefined): string {
  return (tag ?? '').toLowerCase().split(/[-_]/)[0];
}

/**
 * The phone's / browser's language if the app has it, otherwise English.
 * Only the first preferred language counts: a phone set to Japanese opens in English,
 * even if German is further down its list.
 */
export function deviceLocale(): Locale {
  let code = '';
  try {
    // native: the language chosen in the phone settings (also the per-app language on Android 13+ / iOS)
    const first = getLocales()[0];
    code = languageOf(first?.languageCode ?? first?.languageTag);
  } catch {
    code = '';
  }
  if (!code) {
    try {
      if (typeof navigator !== 'undefined' && typeof navigator.language === 'string') code = languageOf(navigator.language);
      if (!code) code = languageOf(Intl.DateTimeFormat().resolvedOptions().locale);
    } catch {
      code = '';
    }
  }
  return isLocale(code) ? code : FALLBACK_LOCALE;
}

/** Language of the app right now, for code outside React (API headers, error texts). */
let current: Locale = deviceLocale();
export const getCurrentLocale = (): Locale => current;
export const setCurrentLocale = (locale: Locale) => {
  current = locale;
};
