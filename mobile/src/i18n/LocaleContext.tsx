import React, { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import * as SecureStore from 'expo-secure-store';
import { en } from './locales/en';
import { tr, type TranslationSchema } from './locales/tr';

export type Locale = 'tr' | 'en';

type LocaleContextValue = {
  locale: Locale;
  setLocale: (locale: Locale) => void;
  t: (key: string, params?: Record<string, string | number>) => string;
  dateLocale: string;
};

const LOCALE_KEY = 'app_locale';

const dictionaries: Record<Locale, TranslationSchema> = { tr, en };

function resolve(obj: TranslationSchema, path: string): string {
  const keys = path.split('.');
  let current: unknown = obj;
  for (const key of keys) {
    if (current == null || typeof current !== 'object') return path;
    current = (current as Record<string, unknown>)[key];
  }
  return typeof current === 'string' ? current : path;
}

function interpolate(text: string, params?: Record<string, string | number>) {
  if (!params) return text;
  return Object.entries(params).reduce(
    (result, [key, value]) => result.replaceAll(`{{${key}}}`, String(value)),
    text
  );
}

const LocaleContext = createContext<LocaleContextValue>({
  locale: 'tr',
  setLocale: () => {},
  t: (key) => key,
  dateLocale: 'tr-TR',
});

export function LocaleProvider({ children }: { children: React.ReactNode }) {
  const [locale, setLocaleState] = useState<Locale>('tr');

  useEffect(() => {
    SecureStore.getItemAsync(LOCALE_KEY).then((stored) => {
      if (stored === 'tr' || stored === 'en') {
        setLocaleState(stored);
      }
    });
  }, []);

  const setLocale = useCallback((next: Locale) => {
    setLocaleState(next);
    SecureStore.setItemAsync(LOCALE_KEY, next);
  }, []);

  const dictionary = dictionaries[locale];

  const t = useCallback(
    (key: string, params?: Record<string, string | number>) =>
      interpolate(resolve(dictionary, key), params),
    [dictionary]
  );

  const value = useMemo<LocaleContextValue>(
    () => ({
      locale,
      setLocale,
      t,
      dateLocale: locale === 'tr' ? 'tr-TR' : 'en-US',
    }),
    [locale, setLocale, t]
  );

  return <LocaleContext.Provider value={value}>{children}</LocaleContext.Provider>;
}

export function useTranslation() {
  return useContext(LocaleContext);
}
