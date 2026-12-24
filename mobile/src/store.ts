import AsyncStorage from '@react-native-async-storage/async-storage';
import * as SecureStore from 'expo-secure-store';

/** Tokens go in the device keychain; saved copies and queued changes in ordinary storage. All cleared on sign-out. */
export interface Session { server: string; accessToken: string; refreshToken: string }
export interface Change { id: string; path: string; method: string; body?: string; error?: string }

const SESSION = 'my365.session';
const CACHE = 'my365.cache:';
const QUEUE = 'my365.queue';

export async function loadSession(): Promise<Session | null> {
  try { return JSON.parse((await SecureStore.getItemAsync(SESSION)) ?? 'null'); } catch { return null; }
}
export const saveSession = (s: Session) => SecureStore.setItemAsync(SESSION, JSON.stringify(s));

export async function clearAll() {
  await SecureStore.deleteItemAsync(SESSION);
  const keys = (await AsyncStorage.getAllKeys()).filter((k) => k.startsWith(CACHE) || k === QUEUE);
  await AsyncStorage.multiRemove(keys);
}

export const remember = (path: string, text: string) => AsyncStorage.setItem(CACHE + path, text);
export const recall = (path: string) => AsyncStorage.getItem(CACHE + path);

export async function queue(): Promise<Change[]> {
  try { return JSON.parse((await AsyncStorage.getItem(QUEUE)) ?? '[]'); } catch { return []; }
}
export const setQueue = (changes: Change[]) => AsyncStorage.setItem(QUEUE, JSON.stringify(changes));
