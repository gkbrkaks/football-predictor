import { useEffect, useMemo, useRef, useState } from 'react';
import { Animated, AppState, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import Ionicons from '@expo/vector-icons/Ionicons';
import { spacing, useTheme } from '../theme';
import { notificationService } from '../services/notificationService';
import { onForegroundMessage, onNotificationTap, onTokenRefresh, registerDevice, type PushData } from './push';
import { navigationRef } from './navigationRef';
import { syncAppBadge } from './badge';
import { openForNotification } from './routes';

interface Banner {
  title: string;
  body: string;
  data: PushData;
}

/**
 * Logged-in only: keeps this phone's push token on the server, opens the right screen when a push is
 * tapped, and shows an in-app banner for pushes that arrive while the app is open.
 */
export function PushManager() {
  const { colors } = useTheme();
  const insets = useSafeAreaInsets();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const [banner, setBanner] = useState<Banner | null>(null);
  const slide = useRef(new Animated.Value(-160)).current;
  const hideTimer = useRef<ReturnType<typeof setTimeout> | null>(null);
  const pendingTap = useRef<PushData | null>(null);

  const open = (data: PushData) => {
    if (data.notificationId) {
      notificationService
        .markRead(Number(data.notificationId))
        .then(() => syncAppBadge())
        .catch(() => undefined);
    }
    if (!openForNotification(data)) pendingTap.current = data; // navigator not mounted yet (cold start)
  };

  useEffect(() => {
    registerDevice().catch(() => undefined);
    syncAppBadge();
    const appState = AppState.addEventListener('change', (state) => {
      if (state === 'active') syncAppBadge();
    });
    const offRefresh = onTokenRefresh(() => registerDevice().catch(() => undefined));
    const offTap = onNotificationTap(open);
    const offForeground = onForegroundMessage((title, body, data) => {
      setBanner({ title, body, data });
      syncAppBadge();
    });
    const retry = setInterval(() => {
      if (pendingTap.current && navigationRef.isReady()) {
        const data = pendingTap.current;
        pendingTap.current = null;
        openForNotification(data);
      }
    }, 500);
    return () => {
      appState.remove();
      offRefresh();
      offTap();
      offForeground();
      clearInterval(retry);
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    if (!banner) return;
    Animated.spring(slide, { toValue: 0, useNativeDriver: true }).start();
    if (hideTimer.current) clearTimeout(hideTimer.current);
    hideTimer.current = setTimeout(() => dismiss(), 4500);
    return () => {
      if (hideTimer.current) clearTimeout(hideTimer.current);
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [banner]);

  const dismiss = () => {
    Animated.timing(slide, { toValue: -160, duration: 200, useNativeDriver: true }).start(() => setBanner(null));
  };

  if (!banner) return null;
  return (
    <Animated.View
      pointerEvents="box-none"
      style={[styles.wrap, { paddingTop: insets.top + spacing.xs, transform: [{ translateY: slide }] }]}
    >
      <TouchableOpacity
        style={styles.banner}
        activeOpacity={0.9}
        onPress={() => {
          const data = banner.data;
          dismiss();
          open(data);
        }}
      >
        <View style={styles.icon}>
          <Ionicons name="notifications" size={18} color={colors.hero} />
        </View>
        <View style={{ flex: 1 }}>
          <Text style={styles.title} numberOfLines={1}>{banner.title}</Text>
          {banner.body ? <Text style={styles.body} numberOfLines={2}>{banner.body}</Text> : null}
        </View>
        <TouchableOpacity onPress={dismiss} hitSlop={10}>
          <Ionicons name="close" size={18} color={colors.onHeroMuted} />
        </TouchableOpacity>
      </TouchableOpacity>
    </Animated.View>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    wrap: { position: 'absolute', top: 0, left: 0, right: 0, paddingHorizontal: spacing.md, zIndex: 1000, elevation: 20 },
    banner: {
      flexDirection: 'row', alignItems: 'center', gap: spacing.sm, padding: spacing.md, borderRadius: 16,
      backgroundColor: colors.hero, maxWidth: 640, width: '100%', alignSelf: 'center',
      shadowColor: '#000', shadowOffset: { width: 0, height: 6 }, shadowOpacity: 0.25, shadowRadius: 14,
    },
    icon: {
      width: 32, height: 32, borderRadius: 16, backgroundColor: colors.selection,
      alignItems: 'center', justifyContent: 'center',
    },
    title: { color: colors.onHero, fontWeight: '800', fontSize: 14 },
    body: { color: colors.onHeroMuted, fontSize: 13, marginTop: 2, lineHeight: 17 },
  });
}
