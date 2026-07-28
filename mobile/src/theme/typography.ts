import { TextStyle } from 'react-native';
import { colors } from './colors';

export const typography = {
  hero: {
    fontSize: 28,
    fontWeight: '800',
    color: colors.text,
    letterSpacing: -0.5,
  } as TextStyle,
  h1: {
    fontSize: 24,
    fontWeight: '700',
    color: colors.text,
    letterSpacing: -0.3,
  } as TextStyle,
  h2: {
    fontSize: 20,
    fontWeight: '700',
    color: colors.text,
  } as TextStyle,
  h3: {
    fontSize: 17,
    fontWeight: '600',
    color: colors.text,
  } as TextStyle,
  body: {
    fontSize: 15,
    fontWeight: '400',
    color: colors.text,
    lineHeight: 22,
  } as TextStyle,
  bodyMedium: {
    fontSize: 15,
    fontWeight: '500',
    color: colors.text,
  } as TextStyle,
  caption: {
    fontSize: 13,
    fontWeight: '400',
    color: colors.textSecondary,
    lineHeight: 18,
  } as TextStyle,
  label: {
    fontSize: 12,
    fontWeight: '600',
    color: colors.textLight,
    textTransform: 'uppercase',
    letterSpacing: 0.6,
  } as TextStyle,
  button: {
    fontSize: 15,
    fontWeight: '700',
    color: colors.textInverse,
  } as TextStyle,
};
