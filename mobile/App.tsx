import { StatusBar } from 'expo-status-bar';
import { ReactNode, useEffect, useState } from 'react';
import { ActivityIndicator, BackHandler, Pressable, StyleSheet, Text, View } from 'react-native';
import { SafeAreaProvider, SafeAreaView } from 'react-native-safe-area-context';
import { get, restore } from './src/api';
import Family from './src/screens/Family';
import Focus from './src/screens/Focus';
import { Goals, Habits, Tasks } from './src/screens/Lists';
import SignIn from './src/screens/SignIn';
import Today from './src/screens/Today';
import Coach from './src/screens/Coach';
import { DailyLog, Money, Reviews } from './src/screens/Journal';
import Plan from './src/screens/Plan';
import Records from './src/screens/Records';
import Schedule from './src/screens/Schedule';
import Settings from './src/screens/Settings';
import Insights from './src/screens/Insights';
import Upgrade, { syncPurchases } from './src/screens/Upgrade';
import { Button, colors, Screen } from './src/ui';

/** Areas the primary role has switched off are left out of the menu, as on the web. */
const OPTIONAL: Record<string, string> = { Study: 'student', Work: 'work', Business: 'business', Learning: 'learning', Wellness: 'wellness', Money: 'money' };

const TABS = ['Today', 'Schedule', 'Tasks', 'Family', 'More'] as const;

const MORE: [string, () => ReactNode][] = [
  ['Plan my week', () => <Plan />],
  ['Focus timer', () => <Focus />],
  ['Goals', () => <Goals />],
  ['Habits', () => <Habits />],
  ['Daily log', () => <DailyLog />],
  ['Reviews', () => <Reviews />],
  ['Money', () => <Money />],
  ['Coach', () => <Coach />],
  ['Study', () => <Records area="student" title="Study" />],
  ['Work', () => <Records area="work" title="Work" />],
  ['Business', () => <Records area="business" title="Business" />],
  ['Learning', () => <Records area="learning" title="Learning" />],
  ['Wellness', () => <Records area="wellness" title="Wellness" />],
  ['Insights', () => <Insights />],
  ['Plan and purchases', () => <Upgrade />],
  ['Settings', () => <Settings />],
];

export default function App() {
  const [signedIn, setSignedIn] = useState<boolean>();
  const [tab, setTab] = useState<(typeof TABS)[number]>('Today');
  const [page, setPage] = useState('');
  useEffect(() => { restore(() => setSignedIn(false)).then(setSignedIn); }, []);
  useEffect(() => {
    // The Android back button returns to the menu instead of closing the app.
    const sub = BackHandler.addEventListener('hardwareBackPress', () => { if (tab === 'More' && page) { setPage(''); return true; } return false; });
    return () => sub.remove();
  }, [tab, page]);
  useEffect(() => { if (signedIn) syncPurchases(); }, [signedIn]);
  const [areas, setAreas] = useState<string[]>();
  useEffect(() => {
    if (signedIn && tab === 'More' && !page) get<any[]>('/profiles').then((r) => setAreas(r.data.find((p) => p.isPrimary)?.areas?.split(',')), () => {});
  }, [signedIn, tab, page]);
  const shown = MORE.filter(([name]) => !areas || !OPTIONAL[name] || areas.includes(OPTIONAL[name]));
  const open = MORE.find(([name]) => name === page);

  return (
    <SafeAreaProvider>
      <SafeAreaView style={styles.root}>
        <StatusBar style="dark" />
        {signedIn === undefined ? <ActivityIndicator style={{ flex: 1 }} />
          : !signedIn ? <SignIn onDone={() => { setTab('Today'); setPage(''); setSignedIn(true); }} />
          : <>
            <View style={{ flex: 1 }}>
              {tab === 'Today' && <Today />}
              {tab === 'Schedule' && <Schedule />}
              {tab === 'Tasks' && <Tasks />}
              {tab === 'Family' && <Family />}
              {tab === 'More' && (open ? open[1]() : <Screen title="More">{shown.map(([name]) => <Button key={name} label={name} quiet onPress={() => setPage(name)} />)}</Screen>)}
            </View>
            <View style={styles.tabs} accessibilityRole="tablist">
              {TABS.map((t) => <Pressable key={t} style={styles.tab} accessibilityRole="tab" accessibilityState={{ selected: t === tab }} onPress={() => { setTab(t); setPage(''); }}>
                <Text style={{ color: t === tab ? colors.main : colors.muted, fontWeight: t === tab ? '700' : '400' }}>{t}</Text>
              </Pressable>)}
            </View>
          </>}
      </SafeAreaView>
    </SafeAreaProvider>
  );
}

const styles = StyleSheet.create({
  root: { flex: 1, backgroundColor: colors.bg },
  tabs: { flexDirection: 'row', borderTopWidth: 1, borderTopColor: '#e5e7eb', backgroundColor: colors.card },
  tab: { flex: 1, alignItems: 'center', paddingVertical: 14 },
});
