import { useWindowDimensions } from 'react-native';

export const breakpoints = {
  tablet: 768,
  desktop: 1100,
} as const;

/**
 * Layout values derived from the window width, so screens adapt to phones, tablets,
 * landscape and the web without separate layouts.
 */
export function useResponsive() {
  const { width, height } = useWindowDimensions();
  const isTablet = width >= breakpoints.tablet;
  const isDesktop = width >= breakpoints.desktop;
  return {
    width,
    height,
    isTablet,
    isDesktop,
    /** Max width of a single-column reading layout (forms, detail screens). */
    readableWidth: 720,
    /** Max width of list/grid layouts. */
    contentMaxWidth: isDesktop ? 1200 : isTablet ? 960 : width,
    /** Columns for card grids (match cards, league cards). */
    columns: isDesktop ? 3 : isTablet ? 2 : 1,
    gutter: isTablet ? 24 : 16,
  };
}
