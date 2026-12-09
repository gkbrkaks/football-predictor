/** Browser version of storage.ts: localStorage (may be unavailable, e.g. blocked site data). */
function local(): Storage | null {
  try {
    return typeof window !== 'undefined' ? window.localStorage : null;
  } catch {
    return null;
  }
}

export const storage = {
  getItem: async (key: string): Promise<string | null> => local()?.getItem(key) ?? null,
  setItem: async (key: string, value: string): Promise<void> => {
    local()?.setItem(key, value);
  },
  deleteItem: async (key: string): Promise<void> => {
    local()?.removeItem(key);
  },
};
