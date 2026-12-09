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

/** The phone's / browser's language if the app has it, otherwise English. */
export function deviceLocale(): Locale {
  let tag = '';
  try {
    if (typeof navigator !== 'undefined' && typeof navigator.language === 'string') tag = navigator.language;
    if (!tag) tag = Intl.DateTimeFormat().resolvedOptions().locale ?? '';
  } catch {
    tag = '';
  }
  const code = tag.toLowerCase().split(/[-_]/)[0];
  return isLocale(code) ? code : FALLBACK_LOCALE;
}

/** Language of the app right now, for code outside React (API headers, error texts). */
let current: Locale = deviceLocale();
export const getCurrentLocale = (): Locale => current;
export const setCurrentLocale = (locale: Locale) => {
  current = locale;
};
