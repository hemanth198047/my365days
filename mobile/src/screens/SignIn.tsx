import { useState } from 'react';
import { TextInput } from 'react-native';
import { signIn } from '../api';
import { Button, Card, Line, Screen, styles } from '../ui';

export default function SignIn({ onDone }: { onDone: () => void }) {
  const [server, setServer] = useState(process.env.EXPO_PUBLIC_API_URL ?? '');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const submit = async () => {
    setError('');
    try { await signIn(server, email.trim(), password); onDone(); } catch (e) { setError((e as Error).message); }
  };
  return (
    <Screen title="My365Days" note={error}>
      <Card>
        <TextInput style={styles.input} value={server} onChangeText={setServer} placeholder="Server address" accessibilityLabel="Server address" autoCapitalize="none" autoCorrect={false} keyboardType="url" />
        <TextInput style={styles.input} value={email} onChangeText={setEmail} placeholder="Email" accessibilityLabel="Email" autoCapitalize="none" autoComplete="email" keyboardType="email-address" />
        <TextInput style={styles.input} value={password} onChangeText={setPassword} placeholder="Password" accessibilityLabel="Password" secureTextEntry autoComplete="current-password" />
        <Button label="Sign in" onPress={submit} />
        <Line muted>Create your account in the web app first.</Line>
      </Card>
    </Screen>
  );
}
