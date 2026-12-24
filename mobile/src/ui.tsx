import { ReactNode, useCallback, useEffect, useState } from 'react';
import { Pressable, RefreshControl, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';
import { change, flush, get } from './api';
import { queue } from './store';

export const colors = { bg: '#f6f7fb', card: '#ffffff', text: '#111827', muted: '#6b7280', main: '#0b6e69', danger: '#b91c1c' };

export const hm = (min: number) => `${String(Math.floor(min / 60) % 24).padStart(2, '0')}:${String(min % 60).padStart(2, '0')}`;
export const today = () => {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
};

export function useData<T>(path: string) {
  const [data, setData] = useState<T>();
  const [note, setNote] = useState('');
  const [busy, setBusy] = useState(false);
  const reload = useCallback(async () => {
    setBusy(true);
    try {
      await flush();
      const r = await get<T>(path);
      const waiting = await queue();
      const refused = waiting.find((c) => c.error);
      setData(r.data);
      setNote(refused ? `A change could not be saved: ${refused.error}`
        : [r.saved && 'Offline: showing a saved copy.', waiting.length > 0 && `${waiting.length} change(s) waiting to be sent.`].filter(Boolean).join(' '));
    } catch (e) {
      setNote((e as Error).message);
    } finally {
      setBusy(false);
    }
  }, [path]);
  useEffect(() => { reload(); }, [reload]);
  const act = useCallback(async (p: string, method: 'POST' | 'PUT' | 'PATCH' | 'DELETE', body?: unknown) => {
    try {
      await change(p, method, body);
      await reload();
    } catch (e) {
      setNote((e as Error).message);
    }
  }, [reload]);
  return { data, note, busy, reload, act };
}

export function Screen({ title, note, busy, onRefresh, children }:
  { title: string; note?: string; busy?: boolean; onRefresh?: () => void; children: ReactNode }) {
  return (
    <ScrollView contentContainerStyle={styles.screen} keyboardShouldPersistTaps="handled"
      refreshControl={onRefresh ? <RefreshControl refreshing={!!busy} onRefresh={onRefresh} /> : undefined}>
      <Text style={styles.title} accessibilityRole="header">{title}</Text>
      {!!note && <Text style={styles.note}>{note}</Text>}
      {children}
    </ScrollView>
  );
}

export const Card = ({ children }: { children: ReactNode }) => <View style={styles.card}>{children}</View>;
export const Line = ({ children, muted }: { children: ReactNode; muted?: boolean }) => <Text style={muted ? styles.muted : styles.text}>{children}</Text>;

export function Button({ label, onPress, quiet }: { label: string; onPress: () => void; quiet?: boolean }) {
  return (
    <Pressable accessibilityRole="button" onPress={onPress} style={({ pressed }) => [styles.button, quiet && styles.quiet, pressed && { opacity: 0.6 }]}>
      <Text style={quiet ? styles.quietText : styles.buttonText}>{label}</Text>
    </Pressable>
  );
}

export function AddRow({ placeholder, onAdd }: { placeholder: string; onAdd: (value: string) => void }) {
  const [value, setValue] = useState('');
  const add = () => { if (value.trim()) { onAdd(value.trim()); setValue(''); } };
  return (
    <View style={styles.row}>
      <TextInput style={[styles.input, { flex: 1 }]} value={value} onChangeText={setValue} placeholder={placeholder}
        accessibilityLabel={placeholder} onSubmitEditing={add} returnKeyType="done" />
      <Button label="Add" onPress={add} />
    </View>
  );
}

export const styles = StyleSheet.create({
  screen: { padding: 16, gap: 12 },
  title: { fontSize: 24, fontWeight: '700', color: colors.text },
  note: { color: colors.danger },
  card: { backgroundColor: colors.card, borderRadius: 12, padding: 14, gap: 8 },
  text: { color: colors.text, fontSize: 16 },
  muted: { color: colors.muted, fontSize: 14 },
  row: { flexDirection: 'row', flexWrap: 'wrap', gap: 8, alignItems: 'center' },
  button: { backgroundColor: colors.main, borderRadius: 8, paddingHorizontal: 14, minHeight: 44, justifyContent: 'center' },
  quiet: { backgroundColor: '#e5e7eb' },
  buttonText: { color: '#fff', fontWeight: '600' },
  quietText: { color: colors.text, fontWeight: '600' },
  input: { borderWidth: 1, borderColor: '#d1d5db', borderRadius: 8, padding: 10, minHeight: 44, backgroundColor: '#fff', color: colors.text },
});
