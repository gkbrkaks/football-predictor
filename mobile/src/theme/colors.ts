export const lightColors = {
  primary: '#0F3D2E',
  primaryLight: '#1B6B4A',
  primaryDark: '#082A1F',
  primaryMuted: '#E8F5EE',
  primarySoft: '#D4EDE0',

  accent: '#C9A227',
  accentSoft: '#FFF8E1',

  background: '#F4F6F5',
  surface: '#FFFFFF',
  surfaceElevated: '#FFFFFF',
  card: '#FFFFFF',

  border: '#E2E8E4',
  borderLight: '#EEF2F0',
  divider: '#E8EDEA',

  text: '#0D1F17',
  textSecondary: '#5C6F66',
  textMuted: '#5C6F66',
  textLight: '#94A89E',
  textInverse: '#FFFFFF',

  danger: '#DC3545',
  dangerSoft: '#FDECEA',
  warning: '#E67E22',
  warningBg: '#FFF3E6',
  success: '#1B6B4A',
  successBg: '#E8F5EE',
  gold: '#C9A227',

  private: '#6B4C9A',
  privateSoft: '#F3EEF9',
  public: '#2B6CB0',
  publicSoft: '#EBF4FF',
  global: '#0F3D2E',

  overlay: 'rgba(13, 31, 23, 0.45)',
  tabBar: '#FFFFFF',
  tabBarBorder: '#E8EDEA',

  pickSelected: '#0F3D2E',
  pickDefault: '#F4F6F5',

  /** Selected odds / coupon picks */
  selection: '#FFC83D',
  selectionBorder: '#E8AE14',
  onSelection: '#1A1A1A',
  /** Hero / header surfaces */
  hero: '#0F3D2E',
  heroSoft: '#1B6B4A',
  onHero: '#FFFFFF',
  onHeroMuted: 'rgba(255,255,255,0.72)',
  live: '#E5484D',
};

export const darkColors = {
  primary: '#2ECC8A',
  primaryLight: '#3DD99A',
  primaryDark: '#1B6B4A',
  primaryMuted: '#1A2E26',
  primarySoft: '#243D32',

  accent: '#E8C547',
  accentSoft: '#3D3520',

  background: '#0D1F17',
  surface: '#152820',
  surfaceElevated: '#1A3028',
  card: '#1A3028',

  border: '#2A4036',
  borderLight: '#243830',
  divider: '#2A4036',

  text: '#E8F0EC',
  textSecondary: '#94A89E',
  textMuted: '#94A89E',
  textLight: '#6B8078',
  textInverse: '#0D1F17',

  danger: '#FF6B6B',
  dangerSoft: '#3D2020',
  warning: '#FFA94D',
  warningBg: '#3D2E1A',
  success: '#2ECC8A',
  successBg: '#1A2E26',
  gold: '#E8C547',

  private: '#9B7EC8',
  privateSoft: '#2A2438',
  public: '#5B9BD5',
  publicSoft: '#1A2838',
  global: '#2ECC8A',

  overlay: 'rgba(0, 0, 0, 0.6)',
  tabBar: '#152820',
  tabBarBorder: '#2A4036',

  pickSelected: '#2ECC8A',
  pickDefault: '#243830',

  selection: '#FFC83D',
  selectionBorder: '#E8AE14',
  onSelection: '#1A1A1A',
  hero: '#123A2C',
  heroSoft: '#1B6B4A',
  onHero: '#FFFFFF',
  onHeroMuted: 'rgba(255,255,255,0.72)',
  live: '#FF6369',
};

/** @deprecated use useTheme().colors */
export const colors = lightColors;

export type ColorPalette = typeof lightColors;
