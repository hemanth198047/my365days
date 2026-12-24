import { useEffect, useState } from 'react';
import { Alert } from 'react-native';
import { change, request, signOut } from '../api';
import { Form } from '../form';
import { keepToken, pushToken, savedToken } from '../push';
import { Button, Card, Line, Screen, useData } from '../ui';

const KINDS: Record<string, string> = { blocks: 'Next block', meetings: 'Meetings', learning: 'Learning sessions', family: 'Family events', health: 'Stand-up breaks', morning: 'Morning priority', evening: 'Evening check-in' };

function Kinds() {
  const q = useData<Record<string, { enabled: boolean; leadMin: number }>>('/reminders/kinds');
  return (
    <Card>
      <Line>Remind me about</Line>
      {!!q.note && <Line muted>{q.note}</Line>}
      {Object.entries(q.data ?? {}).map(([kind, p]) => <Button key={kind} quiet={!p.enabled} label={`${KINDS[kind]}: ${p.enabled ? 'on' : 'off'}`}
        onPress={() => q.act('/reminders/kinds', 'PUT', { kind, enabled: !p.enabled, leadMin: p.leadMin })} />)}
    </Card>
  );
}

export default function Settings() {
  const me = useData<any>('/auth/me');
  const notify = useData<any>('/notifications');
  const [message, setMessage] = useState('');
  const [device, setDevice] = useState<string | null>(null);
  useEffect(() => { savedToken().then(setDevice); }, []);
  const run = async (work: () => Promise<unknown>, done: string) => {
    setMessage('');
    try { await work(); setMessage(done); await notify.reload(); } catch (e) { setMessage((e as Error).message); }
  };
  const togglePush = () => run(async () => {
    if (device) {
      await change('/notifications/targets/remove', 'POST', { kind: 'EXPO', address: device });
      await keepToken(null);
      setDevice(null);
    } else {
      const address = await pushToken();
      await change('/notifications/targets', 'POST', { kind: 'EXPO', address });
      await keepToken(address);
      setDevice(address);
    }
  }, device ? 'Push turned off.' : 'Push turned on.');
  return (
    <Screen title="Settings" note={me.note}>
      {!!message && <Line muted>{message}</Line>}
      {me.data && <Form key={me.data.email} submit="Save" initial={me.data} fields={[
        { name: 'displayName', label: 'Name', kind: 'text', required: true }, { name: 'timezone', label: 'Time zone', kind: 'text', required: true },
        { name: 'currency', label: 'Currency (three letters)', kind: 'text' }]}
        onSubmit={(v) => run(() => change('/auth/me', 'PUT', v), 'Saved.')} />}
      {notify.data && <Card>
        <Line>Reminders</Line>
        <Button label={notify.data.emailReminders ? 'Turn email reminders off' : 'Turn email reminders on'} quiet
          onPress={() => run(() => change('/notifications', 'PUT', { emailReminders: !notify.data.emailReminders }), 'Saved.')} />
        <Button label={device ? 'Turn push off on this device' : 'Turn push on for this device'} quiet onPress={togglePush} />
      </Card>}
      <Kinds />
      <Line muted>Change password</Line>
      <Form submit="Change password" fields={[
        { name: 'current', label: 'Current password', kind: 'secret', required: true },
        { name: 'next', label: 'New password (10 characters or more)', kind: 'secret', required: true }]}
        onSubmit={(v) => run(() => change('/auth/password', 'POST', v), 'Password changed. Other sessions are signed out.')} />
      <Button label="Sign out" quiet onPress={signOut} />
      <Line muted>Delete account. This removes all your data for good. A subscription bought through the App Store or Google Play must be cancelled there.</Line>
      <Form submit="Delete my account" fields={[{ name: 'password', label: 'Password', kind: 'secret', required: true }]}
        onSubmit={(v) => Alert.alert('Delete your account?', 'All your data will be removed. This cannot be undone.', [
          { text: 'Keep it', style: 'cancel' },
          { text: 'Delete', style: 'destructive', onPress: () => run(async () => { await request('/account/delete', v); await signOut(); }, '') }])} />
    </Screen>
  );
}
