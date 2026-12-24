import AsyncStorage from '@react-native-async-storage/async-storage';
import Constants from 'expo-constants';
import * as Notifications from 'expo-notifications';
import { Platform } from 'react-native';

const KEY = 'my365.push';

/** Needs an Expo project id in the build (see the mobile build guide) and a real device. */
export async function pushToken(): Promise<string> {
  const projectId: string | undefined = Constants.expoConfig?.extra?.eas?.projectId;
  if (!projectId) throw new Error('This build is not set up for push notifications');
  if (Platform.OS === 'android') {
    await Notifications.setNotificationChannelAsync('default', { name: 'Plan reminders', importance: Notifications.AndroidImportance.DEFAULT });
  }
  if (!(await Notifications.requestPermissionsAsync()).granted) throw new Error('Notifications are not allowed for this app');
  return (await Notifications.getExpoPushTokenAsync({ projectId })).data;
}

export const savedToken = () => AsyncStorage.getItem(KEY);
export const keepToken = (t: string | null) => (t ? AsyncStorage.setItem(KEY, t) : AsyncStorage.removeItem(KEY));
