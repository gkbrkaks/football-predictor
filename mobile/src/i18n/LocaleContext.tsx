import React, { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { storage } from '../utils/storage';
import { en } from './locales/en';
import { tr, type TranslationSchema } from './locales/tr';
import { de } from './locales/de';
import { es } from './locales/es';
import { pt } from './locales/pt';
import { fr } from './locales/fr';
import { it } from './locales/it';
import { nl } from './locales/nl';
import { ru } from './locales/ru';
import { az } from './locales/az';
import { LANGUAGES, deviceLocale, isLocale, setCurrentLocale, type Locale } from './languages';

export type { Locale };

type LocaleContextValue = {
  locale: Locale;
  setLocale: (locale: Locale) => void;
  t: (key: string, params?: Record<string, string | number>) => string;
  dateLocale: string;
};

const LOCALE_KEY = 'app_locale';

const dictionaries: Record<Locale, TranslationSchema> = { tr, en, de, es, pt, fr, it, nl, ru, az };

function resolve(obj: TranslationSchema, path: string): string {
  const keys = path.split('.');
  let current: unknown = obj;
  for (const key of keys) {
    if (current == null || typeof current !== 'object') return path;
    current = (current as Record<string, unknown>)[key];
  }
  return typeof current === 'string' ? current : path;
}

/** Text for a key in this language; English, then Turkish, when a translation is missing. */
function lookup(dictionary: TranslationSchema, key: string): string {
  for (const d of [dictionary, en, tr]) {
    const text = resolve(d, key);
    if (text !== key) return text;
  }
  return key;
}

let currentTranslate: (key: string, params?: Record<string, string | number>) => string = (key) => key;
/** Translate outside React components (e.g. error helpers). */
export const translate = (key: string, params?: Record<string, string | number>) => currentTranslate(key, params);

function interpolate(text: string, params?: Record<string, string | number>) {
  if (!params) return text;
  return Object.entries(params).reduce(
    (result, [key, value]) => result.replaceAll(`{{${key}}}`, String(value)),
    text
  );
}

const LocaleContext = createContext<LocaleContextValue>({
  locale: 'en',
  setLocale: () => {},
  t: (key) => key,
  dateLocale: 'en-US',
});

export function LocaleProvider({ children }: { children: React.ReactNode }) {
  const [locale, setLocaleState] = useState<Locale>(() => deviceLocale());

  useEffect(() => {
    storage.getItem(LOCALE_KEY).then((stored) => {
      if (isLocale(stored)) {
        setLocaleState(stored);
      }
    });
  }, []);

  const setLocale = useCallback((next: Locale) => {
    setLocaleState(next);
    storage.setItem(LOCALE_KEY, next);
  }, []);

  setCurrentLocale(locale);

  // Web: the page's lang decides CSS text-transform rules (Turkish turns i into İ when uppercased).
  useEffect(() => {
    if (typeof document !== 'undefined' && document.documentElement) {
      document.documentElement.lang = LANGUAGES.find((l) => l.code === locale)?.dateLocale ?? locale;
    }
  }, [locale]);

  const dictionary = dictionaries[locale];

  const t = useCallback(
    (key: string, params?: Record<string, string | number>) =>
      interpolate(lookup(dictionary, key), params),
    [dictionary]
  );
  currentTranslate = t;

  const value = useMemo<LocaleContextValue>(
    () => ({
      locale,
      setLocale,
      t,
      dateLocale: LANGUAGES.find((l) => l.code === locale)?.dateLocale ?? 'en-US',
    }),
    [locale, setLocale, t]
  );

  return <LocaleContext.Provider value={value}>{children}</LocaleContext.Provider>;
}

export function useTranslation() {
  return useContext(LocaleContext);
}
