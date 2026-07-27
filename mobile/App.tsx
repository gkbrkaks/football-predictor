import { useEffect, useState } from 'react';
import * as SecureStore from 'expo-secure-store';
import { NavigationContainer } from '@react-navigation/native';
import { createNativeStackNavigator } from '@react-navigation/native-stack';
import { createBottomTabNavigator } from '@react-navigation/bottom-tabs';
import { SafeAreaProvider } from 'react-native-safe-area-context';
import { StatusBar } from 'expo-status-bar';
import { LoginScreen } from './src/screens/LoginScreen';
import { RegisterScreen } from './src/screens/RegisterScreen';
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
import { setOnUnauthorized } from './src/services/api';
import { authService } from './src/services/authService';
import { colors } from './src/theme/colors';
import type { LeaguesStackParamList, MatchesStackParamList, RootStackParamList } from './src/navigation/types';

const AuthStack = createNativeStackNavigator();
const RootStack = createNativeStackNavigator<RootStackParamList>();
const Tab = createBottomTabNavigator();
const MatchesStack = createNativeStackNavigator<MatchesStackParamList>();
const LeaguesStack = createNativeStackNavigator<LeaguesStackParamList>();

function MatchesNavigator() {
  return (
    <MatchesStack.Navigator>
      <MatchesStack.Screen
        name="MatchesList"
        component={MatchesScreen}
        options={{ title: 'Maçlar' }}
      />
      <MatchesStack.Screen
        name="MatchDetail"
        component={MatchDetailScreen}
        options={{ title: 'Maç Detayı' }}
      />
    </MatchesStack.Navigator>
  );
}

function LeaguesNavigator() {
  return (
    <LeaguesStack.Navigator>
      <LeaguesStack.Screen
        name="LeaguesList"
        component={LeaguesScreen}
        options={{ title: 'Ligler' }}
      />
      <LeaguesStack.Screen
        name="LeagueDetail"
        component={LeagueDetailScreen}
        options={{ title: 'Lig Detayı' }}
      />
    </LeaguesStack.Navigator>
  );
}

function MainTabs({ onLogout }: { onLogout: () => void }) {
  return (
    <Tab.Navigator
      screenOptions={{
        tabBarActiveTintColor: colors.primary,
        headerStyle: { backgroundColor: colors.background },
      }}
    >
      <Tab.Screen
        name="Home"
        component={HomeScreen}
        options={{ title: 'Ana Sayfa', tabBarLabel: 'Ana Sayfa' }}
      />
      <Tab.Screen
        name="MatchesTab"
        component={MatchesNavigator}
        options={{ title: 'Maçlar', headerShown: false, tabBarLabel: 'Maçlar' }}
      />
      <Tab.Screen
        name="MyPredictions"
        component={MyPredictionsScreen}
        options={{ title: 'Kuponum', tabBarLabel: 'Kuponum' }}
      />
      <Tab.Screen
        name="Leaderboard"
        component={LeaderboardScreen}
        options={{ title: 'Sıralama', tabBarLabel: 'Sıralama' }}
      />
      <Tab.Screen
        name="LeaguesTab"
        component={LeaguesNavigator}
        options={{ title: 'Ligler', headerShown: false, tabBarLabel: 'Ligler' }}
      />
      <Tab.Screen
        name="Profile"
        options={{ title: 'Profil', tabBarLabel: 'Profil' }}
      >
        {() => <ProfileScreen onLogout={onLogout} />}
      </Tab.Screen>
    </Tab.Navigator>
  );
}

function AppNavigator({ onLogout }: { onLogout: () => void }) {
  return (
    <RootStack.Navigator>
      <RootStack.Screen name="MainTabs" options={{ headerShown: false }}>
        {() => <MainTabs onLogout={onLogout} />}
      </RootStack.Screen>
      <RootStack.Screen
        name="Notifications"
        component={NotificationsScreen}
        options={{ title: 'Bildirimler' }}
      />
      <RootStack.Screen
        name="MatchDetail"
        component={MatchDetailScreen}
        options={{ title: 'Maç Detayı' }}
      />
      <RootStack.Screen
        name="LeagueDetail"
        component={LeagueDetailScreen}
        options={{ title: 'Lig Detayı' }}
      />
      <RootStack.Screen
        name="CouponMatches"
        component={MatchesScreen}
        options={({ route }) => ({
          title: route.params?.leagueName ?? 'Kupon',
        })}
      />
      <RootStack.Screen
        name="AddFriend"
        component={AddFriendScreen}
        options={{ title: 'Arkadaş Ekle' }}
      />
      <RootStack.Screen
        name="FriendRequests"
        component={FriendRequestsScreen}
        options={{ title: 'Arkadaşlık İstekleri' }}
      />
      <RootStack.Screen
        name="Friends"
        component={FriendsScreen}
        options={{ title: 'Arkadaşlarım' }}
      />
      <RootStack.Screen
        name="FriendProfile"
        component={FriendProfileScreen}
        options={{ title: 'Profil' }}
      />
      <RootStack.Screen
        name="LeagueInviteFriends"
        component={LeagueInviteFriendsScreen}
        options={{ title: 'Arkadaş Davet Et' }}
      />
      <RootStack.Screen
        name="IncomingLeagueInvitations"
        component={IncomingLeagueInvitationsScreen}
        options={{ title: 'Lig Davetleri' }}
      />
    </RootStack.Navigator>
  );
}

export default function App() {
  const [token, setToken] = useState<string | null>(null);
  const [authScreen, setAuthScreen] = useState<'login' | 'register'>('login');

  const refreshToken = () => SecureStore.getItemAsync('token').then(setToken);

  const logout = async () => {
    await authService.logout();
    setToken(null);
    setAuthScreen('login');
  };

  useEffect(() => {
    setOnUnauthorized(() => {
      setToken(null);
      setAuthScreen('login');
    });

    const bootstrap = async () => {
      const stored = await SecureStore.getItemAsync('token');
      if (!stored) {
        setToken(null);
        return;
      }
      try {
        await authService.me();
        setToken(stored);
      } catch {
        await SecureStore.deleteItemAsync('token');
        setToken(null);
      }
    };

    bootstrap();
  }, []);

  return (
    <SafeAreaProvider>
      <NavigationContainer>
        <StatusBar style="auto" />
        {token ? (
          <AppNavigator onLogout={logout} />
        ) : (
          <AuthStack.Navigator screenOptions={{ headerShown: false }}>
            {authScreen === 'login' ? (
              <AuthStack.Screen name="Login">
                {() => (
                  <LoginScreen
                    onSuccess={refreshToken}
                    onRegister={() => setAuthScreen('register')}
                  />
                )}
              </AuthStack.Screen>
            ) : (
              <AuthStack.Screen name="Register">
                {() => (
                  <RegisterScreen
                    onSuccess={refreshToken}
                    onLogin={() => setAuthScreen('login')}
                  />
                )}
              </AuthStack.Screen>
            )}
          </AuthStack.Navigator>
        )}
      </NavigationContainer>
    </SafeAreaProvider>
  );
}
