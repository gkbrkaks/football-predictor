import './src/utils/alertPolyfill';
import { useEffect, useState, type ReactNode } from 'react';
import { LoadingScreen } from './src/components/ui';
import { NavigationContainer } from '@react-navigation/native';
import { navigationRef } from './src/push/navigationRef';
import { PushManager } from './src/push/PushManager';
import { initPushBackgroundHandler, unregisterDevice } from './src/push/push';
import { setAppBadgeCount } from './src/push/badge';

initPushBackgroundHandler();
import { createNativeStackNavigator } from '@react-navigation/native-stack';
import { createBottomTabNavigator } from '@react-navigation/bottom-tabs';
import { SafeAreaProvider, useSafeAreaInsets } from 'react-native-safe-area-context';
import { StatusBar } from 'expo-status-bar';
import Ionicons from '@expo/vector-icons/Ionicons';
import { LoginScreen } from './src/screens/LoginScreen';
import { RegisterScreen } from './src/screens/RegisterScreen';
import { ForgotPasswordScreen } from './src/screens/ForgotPasswordScreen';

import { HomeScreen } from './src/screens/HomeScreen';
import { MatchesScreen } from './src/screens/MatchesScreen';
import { MatchDetailScreen } from './src/screens/MatchDetailScreen';
import { MyPredictionsScreen } from './src/screens/MyPredictionsScreen';
import { LeaderboardScreen } from './src/screens/LeaderboardScreen';
import { LeaguesScreen } from './src/screens/LeaguesScreen';
import { LeagueDetailScreen } from './src/screens/LeagueDetailScreen';
import { ProfileScreen } from './src/screens/ProfileScreen';
import { NotificationsScreen } from './src/screens/NotificationsScreen';
import { AddFriendScreen } from './src/screens/AddFriendScreen';
import { FriendRequestsScreen } from './src/screens/FriendRequestsScreen';
import { FriendsScreen } from './src/screens/FriendsScreen';
import { FriendProfileScreen } from './src/screens/FriendProfileScreen';
import { LeagueInviteFriendsScreen } from './src/screens/LeagueInviteFriendsScreen';
import { IncomingLeagueInvitationsScreen } from './src/screens/IncomingLeagueInvitationsScreen';
import { SettingsScreen } from './src/screens/SettingsScreen';
import { FriendCouponsScreen } from './src/screens/FriendCouponsScreen';
import { MyStatsScreen } from './src/screens/MyStatsScreen';
import { DeleteAccountScreen } from './src/screens/DeleteAccountScreen';
import { SupportScreen } from './src/screens/SupportScreen';
import { AboutScreen } from './src/screens/AboutScreen';
import { IntroScreen } from './src/screens/IntroScreen';
import { WelcomeScreen } from './src/screens/WelcomeScreen';
import { GuestScreen, type GuestVariant } from './src/screens/GuestScreen';
import { GoogleCompleteScreen } from './src/screens/GoogleCompleteScreen';
import { GuestProvider, type AuthMode } from './src/auth/GuestContext';
import type { GooglePendingSignup } from './src/auth/googleAuth';
import { getCouponDraftState } from './src/stores/couponDraft';
import { storage } from './src/utils/storage';
import { setChecklistState } from './src/utils/onboarding';
import { PremiumScreen } from './src/screens/PremiumScreen';
import { PremiumProvider } from './src/premium/PremiumContext';
import { setOnUnauthorized } from './src/services/api';
import { getSessionToken } from './src/services/session';
import { authService } from './src/services/authService';
import { LocaleProvider, useTranslation } from './src/i18n';
import {
  ThemeProvider,
  useTheme,
  getNavigationTheme,
  getScreenOptions,
  getTabBarOptions,
} from './src/theme';
import type { LeaguesStackParamList, MatchesStackParamList, RootStackParamList } from './src/navigation/types';

const GuestStack = createNativeStackNavigator();
const WELCOME_SEEN_KEY = 'nd_welcome_seen';
const RootStack = createNativeStackNavigator<RootStackParamList>();
const Tab = createBottomTabNavigator();
const MatchesStack = createNativeStackNavigator<MatchesStackParamList>();
const LeaguesStack = createNativeStackNavigator<LeaguesStackParamList>();

type TabIcon = keyof typeof Ionicons.glyphMap;

function TabIcon({ name, focused, color }: { name: TabIcon; focused: boolean; color: string }) {
  // Plain icon: the tab bar gives the icon a fixed-size slot, anything larger (e.g. a pill
  // background) gets clipped on iOS/Android.
  const outline = `${name}-outline` as TabIcon;
  return <Ionicons name={focused ? name : outline} size={22} color={color} />;
}

function MatchesNavigator() {
  const { colors } = useTheme();
  const { t } = useTranslation();
  return (
    <MatchesStack.Navigator screenOptions={getScreenOptions(colors, t('common.back'))}>
      <MatchesStack.Screen name="MatchesList" component={MatchesScreen} options={{ title: t('tabs.matches') }} />
      <MatchesStack.Screen
        name="MatchDetail"
        component={MatchDetailScreen}
        options={{ title: t('nav.matchDetail'), headerBackTitle: t('tabs.matches') }}
      />
    </MatchesStack.Navigator>
  );
}

function LeaguesNavigator() {
  const { colors } = useTheme();
  const { t } = useTranslation();
  return (
    <LeaguesStack.Navigator screenOptions={getScreenOptions(colors, t('common.back'))}>
      <LeaguesStack.Screen name="LeaguesList" component={LeaguesScreen} options={{ title: t('tabs.leagues') }} />
      <LeaguesStack.Screen
        name="LeagueDetail"
        component={LeagueDetailScreen}
        options={{ title: t('nav.leagueDetail'), headerBackTitle: t('tabs.leagues') }}
      />
    </LeaguesStack.Navigator>
  );
}

function MainTabs({ onLogout }: { onLogout: () => void }) {
  const { colors } = useTheme();
  const { t } = useTranslation();
  const insets = useSafeAreaInsets();

  return (
    <Tab.Navigator
      safeAreaInsets={{ top: 0, bottom: 0, left: 0, right: 0 }}
      screenOptions={getTabBarOptions(colors, insets.bottom)}
      // signed up from a guest's odds tap: straight back to the coupon with the pick in it
      initialRouteName={Object.keys(getCouponDraftState().selections).length > 0 ? 'Matches' : 'Home'}
    >
      <Tab.Screen
        name="Home"
        component={HomeScreen}
        options={{
          title: t('tabs.home'),
          headerShown: false, // the screen has its own greeting header
          tabBarLabel: t('tabs.home'),
          tabBarIcon: ({ focused, color }) => <TabIcon name="home" focused={focused} color={color} />,
        }}
      />
      <Tab.Screen
        name="Matches"
        component={MatchesNavigator}
        options={{
          headerShown: false,
          title: t('tabs.matches'),
          tabBarLabel: t('tabs.matches'),
          tabBarIcon: ({ focused, color }) => <TabIcon name="football" focused={focused} color={color} />,
        }}
      />
      <Tab.Screen
        name="MyPredictions"
        component={MyPredictionsScreen}
        options={{
          title: t('tabs.predictions'),
          tabBarLabel: t('tabs.predictions'),
          tabBarIcon: ({ focused, color }) => <TabIcon name="receipt" focused={focused} color={color} />,
        }}
      />
      <Tab.Screen
        name="Leaderboard"
        component={LeaderboardScreen}
        options={{
          title: t('tabs.leaderboard'),
          tabBarLabel: t('tabs.leaderboard'),
          tabBarIcon: ({ focused, color }) => <TabIcon name="stats-chart" focused={focused} color={color} />,
        }}
      />
      <Tab.Screen
        name="Leagues"
        component={LeaguesNavigator}
        options={{
          headerShown: false,
          title: t('tabs.leagues'),
          tabBarLabel: t('tabs.leagues'),
          tabBarIcon: ({ focused, color }) => <TabIcon name="trophy" focused={focused} color={color} />,
        }}
      />
      <Tab.Screen
        name="Profile"
        options={{
          title: t('tabs.profile'),
          tabBarLabel: t('tabs.profile'),
          tabBarIcon: ({ focused, color }) => <TabIcon name="person" focused={focused} color={color} />,
        }}
      >
        {() => <ProfileScreen onLogout={onLogout} />}
      </Tab.Screen>
    </Tab.Navigator>
  );
}

function AppNavigator({ onLogout }: { onLogout: () => void }) {
  const { colors } = useTheme();
  const { t } = useTranslation();
  const rootOptions = getScreenOptions(colors, t('tabs.home'));

  return (
    <RootStack.Navigator screenOptions={rootOptions}>
      <RootStack.Screen name="MainTabs" options={{ headerShown: false, title: t('tabs.home') }}>
        {() => <MainTabs onLogout={onLogout} />}
      </RootStack.Screen>
      <RootStack.Screen
        name="Notifications"
        component={NotificationsScreen}
        options={{ title: t('nav.notifications'), headerBackTitle: t('tabs.home') }}
      />
      <RootStack.Screen
        name="MatchDetail"
        component={MatchDetailScreen}
        options={{ title: t('nav.matchDetail'), headerBackTitle: t('tabs.home') }}
      />
      <RootStack.Screen
        name="LeagueDetail"
        component={LeagueDetailScreen}
        options={{ title: t('nav.leagueDetail'), headerBackTitle: t('tabs.home') }}
      />
      <RootStack.Screen
        name="CouponMatches"
        component={MatchesScreen}
        options={({ route }) => ({
          title: route.params?.leagueName ?? t('nav.coupon'),
          headerBackTitle: t('tabs.home'),
        })}
      />
      <RootStack.Screen
        name="AddFriend"
        component={AddFriendScreen}
        options={{ title: t('nav.addFriend'), headerBackTitle: t('tabs.profile') }}
      />
      <RootStack.Screen
        name="FriendRequests"
        component={FriendRequestsScreen}
        options={{ title: t('nav.friendRequests'), headerBackTitle: t('tabs.profile') }}
      />
      <RootStack.Screen
        name="Friends"
        component={FriendsScreen}
        options={{ title: t('nav.friends'), headerBackTitle: t('tabs.profile') }}
      />
      <RootStack.Screen
        name="FriendProfile"
        component={FriendProfileScreen}
        options={{ title: t('nav.friendProfile'), headerBackTitle: t('nav.friends') }}
      />
      <RootStack.Screen
        name="FriendCoupons"
        component={FriendCouponsScreen}
        options={({ route }) => ({ title: t('friendCoupons.screenTitle', { username: route.params.username }), headerBackTitle: t('common.back') })}
      />
      <RootStack.Screen
        name="MyStats"
        component={MyStatsScreen}
        options={{ title: t('myStats.title'), headerBackTitle: t('tabs.profile') }}
      />
      <RootStack.Screen
        name="LeagueInviteFriends"
        component={LeagueInviteFriendsScreen}
        options={{ title: t('nav.leagueInvite'), headerBackTitle: t('common.back') }}
      />
      <RootStack.Screen
        name="IncomingLeagueInvitations"
        component={IncomingLeagueInvitationsScreen}
        options={{ title: t('nav.leagueInvitations'), headerBackTitle: t('tabs.profile') }}
      />
      <RootStack.Screen
        name="Settings"
        component={SettingsScreen}
        options={{ title: t('nav.settings'), headerBackTitle: t('tabs.profile') }}
      />
      <RootStack.Screen
        name="Premium"
        component={PremiumScreen}
        options={{ title: t('premium.title'), headerBackTitle: t('common.back') }}
      />
      <RootStack.Screen
        name="Support"
        component={SupportScreen}
        options={{ title: t('nav.support'), headerBackTitle: t('common.back') }}
      />
      <RootStack.Screen
        name="About"
        component={AboutScreen}
        options={{ title: t('nav.about'), headerBackTitle: t('common.back') }}
      />
      <RootStack.Screen name="Tour" options={{ headerShown: false, presentation: 'fullScreenModal' }}>
        {({ navigation }) => <IntroScreen replay onAccepted={() => navigation.goBack()} />}
      </RootStack.Screen>
      <RootStack.Screen
        name="DeleteAccount"
        options={{ title: t('nav.deleteAccount'), headerBackTitle: t('common.back') }}
      >
        {() => <DeleteAccountScreen onDeleted={onLogout} />}
      </RootStack.Screen>
    </RootStack.Navigator>
  );
}

function AppContent({
  token,
  onLogout,
  refreshToken,
}: {
  token: string | null;
  onLogout: () => void;
  refreshToken: () => void;
}) {
  const { isDark } = useTheme();

  return (
    <>
      <StatusBar style={isDark ? 'light' : 'dark'} />
      {token ? (
        // store connection + premium state only for logged-in users
        <PremiumProvider>
          <DisclaimerGate>
            <AppNavigator onLogout={onLogout} />
            <PushManager />
          </DisclaimerGate>
        </PremiumProvider>
      ) : (
        <GuestRoot onSignedIn={refreshToken} />
      )}
    </>
  );
}

type GuestNav = { navigate: (name: string, params?: object) => void; goBack: () => void; reset: (s: object) => void };

/** Nobody signed in: the app can be looked around in; doing anything opens the sign-up sheet. */
function GuestRoot({ onSignedIn }: { onSignedIn: () => void }) {
  const [welcomeSeen, setWelcomeSeen] = useState<boolean | null>(null);
  useEffect(() => {
    storage.getItem(WELCOME_SEEN_KEY).then((v) => setWelcomeSeen(!!v)).catch(() => setWelcomeSeen(true));
  }, []);
  const nav = navigationRef as unknown as GuestNav;
  const openAuth = (mode: AuthMode | 'google', pending?: GooglePendingSignup) => nav.navigate('Auth', { mode, pending });
  const signedIn = () => {
    storage.setItem(WELCOME_SEEN_KEY, '1').catch(() => undefined);
    onSignedIn();
  };
  if (welcomeSeen === null) return <LoadingScreen />;

  return (
    <GuestProvider onSignedIn={signedIn} onOpenAuth={(m) => openAuth(m)} onGooglePending={(p) => openAuth('google', p)}>
      <GuestStack.Navigator screenOptions={{ headerShown: false }} initialRouteName={welcomeSeen ? 'GuestTabs' : 'Welcome'}>
        <GuestStack.Screen name="Welcome">
          {() => (
            <WelcomeScreen
              onBrowse={() => {
                storage.setItem(WELCOME_SEEN_KEY, '1').catch(() => undefined);
                nav.reset({ index: 0, routes: [{ name: 'GuestTabs' }] });
              }}
              onRegister={() => openAuth('register')}
              onLogin={() => openAuth('login')}
              onSignedIn={signedIn}
              onGooglePending={(p) => openAuth('google', p)}
            />
          )}
        </GuestStack.Screen>
        <GuestStack.Screen name="GuestTabs">
          {() => <GuestTabs onSignedIn={signedIn} onGooglePending={(p) => openAuth('google', p)} />}
        </GuestStack.Screen>
        <GuestStack.Screen name="Auth" options={{ presentation: 'modal' }}>
          {({ route }) => (
            <AuthFlow
              initialMode={(route.params as { mode?: AuthMode | 'google' } | undefined)?.mode ?? 'login'}
              pending={(route.params as { pending?: GooglePendingSignup } | undefined)?.pending}
              onSignedIn={signedIn}
              onClose={() => nav.goBack()}
            />
          )}
        </GuestStack.Screen>
      </GuestStack.Navigator>
    </GuestProvider>
  );
}

function GuestTabs({ onSignedIn, onGooglePending }: { onSignedIn: () => void; onGooglePending: (p: GooglePendingSignup) => void }) {
  const { colors } = useTheme();
  const { t } = useTranslation();
  const insets = useSafeAreaInsets();
  const guest = (variant: GuestVariant) => () => (
    <GuestScreen variant={variant} onSignedIn={onSignedIn} onGooglePending={onGooglePending} />
  );

  return (
    <Tab.Navigator
      safeAreaInsets={{ top: 0, bottom: 0, left: 0, right: 0 }}
      screenOptions={getTabBarOptions(colors, insets.bottom)}
    >
      <Tab.Screen
        name="Home"
        options={{
          title: t('tabs.home'), headerShown: false, tabBarLabel: t('tabs.home'),
          tabBarIcon: ({ focused, color }) => <TabIcon name="home" focused={focused} color={color} />,
        }}
      >
        {guest('home')}
      </Tab.Screen>
      <Tab.Screen
        name="Matches"
        component={MatchesNavigator}
        options={{
          headerShown: false, title: t('tabs.matches'), tabBarLabel: t('tabs.matches'),
          tabBarIcon: ({ focused, color }) => <TabIcon name="football" focused={focused} color={color} />,
        }}
      />
      <Tab.Screen
        name="MyPredictions"
        options={{
          title: t('tabs.predictions'), tabBarLabel: t('tabs.predictions'),
          tabBarIcon: ({ focused, color }) => <TabIcon name="receipt" focused={focused} color={color} />,
        }}
      >
        {guest('coupons')}
      </Tab.Screen>
      <Tab.Screen
        name="Leaderboard"
        component={LeaderboardScreen}
        options={{
          title: t('tabs.leaderboard'), tabBarLabel: t('tabs.leaderboard'),
          tabBarIcon: ({ focused, color }) => <TabIcon name="stats-chart" focused={focused} color={color} />,
        }}
      />
      <Tab.Screen
        name="Leagues"
        options={{
          title: t('tabs.leagues'), tabBarLabel: t('tabs.leagues'),
          tabBarIcon: ({ focused, color }) => <TabIcon name="trophy" focused={focused} color={color} />,
        }}
      >
        {guest('leagues')}
      </Tab.Screen>
      <Tab.Screen
        name="Profile"
        options={{
          title: t('tabs.profile'), tabBarLabel: t('tabs.profile'),
          tabBarIcon: ({ focused, color }) => <TabIcon name="person" focused={focused} color={color} />,
        }}
      >
        {guest('profile')}
      </Tab.Screen>
    </Tab.Navigator>
  );
}

/** Sign in / sign up / password reset / finishing a Google account, shown as a modal over the guest app. */
function AuthFlow({
  initialMode,
  pending: initialPending,
  onSignedIn,
  onClose,
}: {
  initialMode: AuthMode | 'google';
  pending?: GooglePendingSignup;
  onSignedIn: () => void;
  onClose: () => void;
}) {
  const { t } = useTranslation();
  const [mode, setMode] = useState<AuthMode | 'google'>(initialPending ? 'google' : initialMode);
  const [pending, setPending] = useState<GooglePendingSignup | undefined>(initialPending);
  const [email, setEmail] = useState<string | undefined>();
  const [notice, setNotice] = useState<string | undefined>();
  const toGoogle = (p: GooglePendingSignup) => { setPending(p); setMode('google'); };

  if (mode === 'google' && pending) {
    return <GoogleCompleteScreen pending={pending} onSuccess={onSignedIn} onCancel={onClose} />;
  }
  if (mode === 'forgot') {
    return (
      <ForgotPasswordScreen
        initialEmail={email}
        onBack={() => setMode('login')}
        onDone={(e) => { setEmail(e); setNotice(t('forgot.done')); setMode('login'); }}
      />
    );
  }
  if (mode === 'register') {
    return <RegisterScreen onSuccess={onSignedIn} onLogin={() => setMode('login')} onGooglePending={toGoogle} />;
  }
  return (
    <LoginScreen
      onSuccess={onSignedIn}
      onRegister={() => { setNotice(undefined); setMode('register'); }}
      onForgot={(e) => { setEmail(e); setNotice(undefined); setMode('forgot'); }}
      initialEmail={email}
      notice={notice}
      onClose={onClose}
      onGooglePending={toGoogle}
    />
  );
}

/** Shows the one-time "no real money" screen until the account has accepted it. */
function DisclaimerGate({ children }: { children: ReactNode }) {
  const [needed, setNeeded] = useState<boolean | null>(null);
  const [userId, setUserId] = useState<number | null>(null);
  useEffect(() => {
    authService
      .me()
      .then(({ data }) => {
        setUserId(data.id);
        setNeeded(data.disclaimerAccepted === false);
      })
      .catch(() => setNeeded(false));
  }, []);
  if (needed === null) return <LoadingScreen />;
  if (needed) {
    return (
      <IntroScreen
        onAccepted={() => {
          // new account: show the "getting started" checklist on the home screen
          if (userId != null) setChecklistState(userId, 'active');
          setNeeded(false);
        }}
      />
    );
  }
  return <>{children}</>;
}

export default function App() {
  const [token, setToken] = useState<string | null>(null);
  // false until the stored session has been read: nothing (not the login screen) is shown before that
  const [ready, setReady] = useState(false);

  const refreshToken = () => getSessionToken().then(setToken);

  const logout = async () => {
    await unregisterDevice(); // while the session is still valid
    setAppBadgeCount(0); // the next account starts with a clean icon
    await authService.logout();
    setToken(null);
  };

  useEffect(() => {
    setOnUnauthorized(() => setToken(null)); // back to the guest app

    // Open straight into the app with the stored session. It is checked by the first API call
    // (DisclaimerGate's /me): an expired or revoked session answers 401, which signs out via
    // onUnauthorized. A network error no longer signs the user out.
    getSessionToken()
      .catch(() => null)
      .then((stored) => {
        setToken(stored);
        setReady(true);
      });
  }, []);

  return (
    <SafeAreaProvider>
      <LocaleProvider>
        <ThemeProvider>
          {!ready ? <LoadingScreen /> : <ThemedNavigation
            token={token}
            onLogout={logout}
            refreshToken={refreshToken}
          />}
        </ThemeProvider>
      </LocaleProvider>
    </SafeAreaProvider>
  );
}

function ThemedNavigation(props: {
  token: string | null;
  onLogout: () => void;
  refreshToken: () => void;
}) {
  const { isDark } = useTheme();

  return (
    <NavigationContainer ref={navigationRef} theme={getNavigationTheme(isDark)}>
      <AppContent {...props} />
    </NavigationContainer>
  );
}
