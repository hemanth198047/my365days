import * as Notifications from 'expo-notifications';
import { useEffect, useState } from 'react';
import { Platform, Text, View } from 'react-native';
import { Chips, Form } from '../form';
import { Button, Card, colors, Line, Screen, styles, useData } from '../ui';

const END = 'my365.focus-end';

/** A local notification at the end time, so the session is announced with the app in the background. */
async function alertIn(seconds: number) {
  await Notifications.cancelScheduledNotificationAsync(END).catch(() => {});
  if (seconds < 1) return;
  if (Platform.OS === 'android') await Notifications.setNotificationChannelAsync('default', { name: 'Plan reminders', importance: Notifications.AndroidImportance.DEFAULT });
  if (!(await Notifications.requestPermissionsAsync()).granted) return;
  await Notifications.scheduleNotificationAsync({
    identifier: END,
    content: { title: 'Focus session finished', body: 'Record how it went.' },
    trigger: { type: Notifications.SchedulableTriggerInputTypes.TIME_INTERVAL, seconds, channelId: 'default' },
  });
}

/** Time left comes from the server's start time, so it stays right after the phone sleeps. */
function Countdown({ session, serverNow }: { session: any; serverNow: string }) {
  const [skew] = useState(() => Date.parse(serverNow) - Date.now());
  const [, tick] = useState(0);
  useEffect(() => { const t = setInterval(() => tick((n) => n + 1), 1000); return () => clearInterval(t); }, []);
  const until = session.pausedAt ? Date.parse(session.pausedAt) : Date.now() + skew;
  const elapsed = Math.max(0, Math.floor((until - Date.parse(session.startedAt)) / 1000) - session.pausedSeconds);
  const left = Math.max(0, session.plannedSeconds - elapsed);
  useEffect(() => { alertIn(session.pausedAt ? 0 : left).catch(() => {}); }, [session.id, session.pausedAt]);
  return <Text style={{ fontSize: 48, textAlign: 'center', color: colors.text }} accessibilityRole="timer">
    {String(Math.floor(left / 60)).padStart(2, '0')}:{String(left % 60).padStart(2, '0')}</Text>;
}

export default function Focus() {
  const q = useData<{ session: any; serverNow: string }>('/focus/active');
  const [minutes, setMinutes] = useState('25');
  const s = q.data?.session;
  const finish = (completed: boolean) => { alertIn(0).catch(() => {}); q.act('/focus/finish', 'POST', { completed }); };
  return (
    <Screen title="Focus" note={q.note} busy={q.busy} onRefresh={q.reload}>
      {q.data && !s && <>
        <View style={styles.row}><Button label="5 minute break" quiet onPress={() => q.act('/focus', 'POST', { objective: 'Break', minutes: 5 })} /></View>
        <Chips options={[15, 25, 30, 45, 60, 90].map((m) => ({ value: String(m), label: `${m} min` }))} value={minutes} onChange={setMinutes} />
        <Form submit="Start" fields={[{ name: 'objective', label: 'What will you finish?', kind: 'text', required: true }]}
          onSubmit={(v) => q.act('/focus', 'POST', { objective: v.objective, minutes: Number(minutes) })} />
      </>}
      {s && <Card>
        <Line>{s.objective}</Line>
        <Countdown key={s.id} session={s} serverNow={q.data!.serverNow} />
        <Line muted>{s.pausedAt ? 'Paused · ' : ''}{s.distractions} distraction(s)</Line>
        <View style={styles.row}>
          <Button label={s.pausedAt ? 'Resume' : 'Pause'} quiet onPress={() => q.act(s.pausedAt ? '/focus/resume' : '/focus/pause', 'POST')} />
          <Button label="Distracted" quiet onPress={() => q.act('/focus/distraction', 'POST')} />
          <Button label="Completed" onPress={() => finish(true)} />
          <Button label="Stop" quiet onPress={() => finish(false)} />
        </View>
      </Card>}
    </Screen>
  );
}
