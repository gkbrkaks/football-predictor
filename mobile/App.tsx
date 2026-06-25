import { useEffect, useState } from 'react';
import { Text, TouchableOpacity } from 'react-native';
import * as SecureStore from 'expo-secure-store';
import { NavigationContainer } from '@react-navigation/native';
import { createNativeStackNavigator } from '@react-navigation/native-stack';
import { createBottomTabNavigator } from '@react-navigation/bottom-tabs';
import { SafeAreaProvider } from 'react-native-safe-area-context';
import { StatusBar } from 'expo-status-bar';
import { LoginScreen } from './src/screens/LoginScreen';
import { RegisterScreen } from './src/screens/RegisterScreen';
import { MatchesScreen } from './src/screens/MatchesScreen';
import { MyPredictionsScreen } from './src/screens/MyPredictionsScreen';
import { LeaderboardScreen } from './src/screens/LeaderboardScreen';
import { setOnUnauthorized } from './src/services/api';
import { authService } from './src/services/authService';

const Stack = createNativeStackNavigator();
const Tab = createBottomTabNavigator();

function MainTabs({ onLogout }: { onLogout: () => void }) {
  return (
    <Tab.Navigator
      screenOptions={{
        headerRight: () => (
          <TouchableOpacity onPress={onLogout} style={{ marginRight: 16 }}>
            <Text style={{ color: '#c62828', fontWeight: '600' }}>Çıkış</Text>
          </TouchableOpacity>
        ),
      }}
    >
      <Tab.Screen name="Matches" component={MatchesScreen} options={{ title: 'Maçlar' }} />
      <Tab.Screen name="MyPredictions" component={MyPredictionsScreen} options={{ title: 'Kuponum' }} />
      <Tab.Screen name="Leaderboard" component={LeaderboardScreen} options={{ title: 'Sıralama' }} />
    </Tab.Navigator>
  );
}

export default function App() {
  const [token, setToken] = useState<string | null>(null);
  const [authScreen, setAuthScreen] = useState<'login' | 'register'>('login');

  const refreshToken = () => SecureStore.getItemAsync('token').then(setToken);

  const logout = async () => {
    await authService.logout();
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
        <Stack.Navigator screenOptions={{ headerShown: false }}>
          {token ? (
            <Stack.Screen name="Main">
              {() => <MainTabs onLogout={logout} />}
            </Stack.Screen>
          ) : authScreen === 'login' ? (
            <Stack.Screen name="Login">
              {() => (
                <LoginScreen
                  onSuccess={refreshToken}
                  onRegister={() => setAuthScreen('register')}
                />
              )}
            </Stack.Screen>
          ) : (
            <Stack.Screen name="Register">
              {() => (
                <RegisterScreen
                  onSuccess={refreshToken}
                  onLogin={() => setAuthScreen('login')}
                />
              )}
            </Stack.Screen>
          )}
        </Stack.Navigator>
      </NavigationContainer>
    </SafeAreaProvider>
  );
}
