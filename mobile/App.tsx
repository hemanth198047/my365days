import { StatusBar } from 'expo-status-bar';
import { useEffect, useState } from 'react';
import { ActivityIndicator, Pressable, StyleSheet, Text, View } from 'react-native';
import { SafeAreaProvider, SafeAreaView } from 'react-native-safe-area-context';
import { restore, signOut } from './src/api';
import Family from './src/screens/Family';
import { Goals, Habits, Tasks } from './src/screens/Lists';
import SignIn from './src/screens/SignIn';
import Today from './src/screens/Today';
import { colors } from './src/ui';

const TABS = ['Today', 'Tasks', 'Goals', 'Habits', 'Family'] as const;

export default function App() {
  const [signedIn, setSignedIn] = useState<boolean>();
  const [tab, setTab] = useState<(typeof TABS)[number]>('Today');
  useEffect(() => { restore(() => setSignedIn(false)).then(setSignedIn); }, []);

  return (
    <SafeAreaProvider>
      <SafeAreaView style={styles.root}>
        <StatusBar style="dark" />
        {signedIn === undefined ? <ActivityIndicator style={{ flex: 1 }} />
          : !signedIn ? <SignIn onDone={() => { setTab('Today'); setSignedIn(true); }} />
          : <>
            <View style={{ flex: 1 }}>
              {tab === 'Today' && <Today />}
              {tab === 'Tasks' && <Tasks />}
              {tab === 'Goals' && <Goals />}
              {tab === 'Habits' && <Habits />}
              {tab === 'Family' && <Family onSignOut={signOut} />}
            </View>
            <View style={styles.tabs} accessibilityRole="tablist">
              {TABS.map((t) => <Pressable key={t} style={styles.tab} accessibilityRole="tab" accessibilityState={{ selected: t === tab }} onPress={() => setTab(t)}>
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
