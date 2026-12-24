import { useState } from 'react';
import { TextInput } from 'react-native';
import { forgot, register, signIn } from '../api';
import { Button, Card, Line, Screen, styles } from '../ui';

export default function SignIn({ onDone }: { onDone: () => void }) {
  const [server, setServer] = useState(process.env.EXPO_PUBLIC_API_URL ?? '');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [name, setName] = useState('');
  const [creating, setCreating] = useState(false);
  const [message, setMessage] = useState('');
  const run = async (work: () => Promise<void>) => {
    setMessage('');
    try { await work(); } catch (e) { setMessage((e as Error).message); }
  };
  const submit = () => run(async () => {
    if (creating) await register(server, email.trim(), password, name.trim());
    else await signIn(server, email.trim(), password);
    onDone();
  });
  return (
    <Screen title="My365Days" note={message}>
      <Card>
        <TextInput style={styles.input} value={server} onChangeText={setServer} placeholder="Server address" accessibilityLabel="Server address" autoCapitalize="none" autoCorrect={false} keyboardType="url" />
        {creating && <TextInput style={styles.input} value={name} onChangeText={setName} placeholder="Your name" accessibilityLabel="Your name" autoComplete="name" />}
        <TextInput style={styles.input} value={email} onChangeText={setEmail} placeholder="Email" accessibilityLabel="Email" autoCapitalize="none" autoComplete="email" keyboardType="email-address" />
        <TextInput style={styles.input} value={password} onChangeText={setPassword} placeholder={creating ? 'Password (10 characters or more)' : 'Password'} accessibilityLabel="Password" secureTextEntry autoComplete={creating ? 'new-password' : 'current-password'} />
        <Button label={creating ? 'Create account' : 'Sign in'} onPress={submit} />
        <Button label={creating ? 'I already have an account' : 'Create an account'} quiet onPress={() => setCreating(!creating)} />
        {!creating && <Button label="Forgot password" quiet onPress={() => run(async () => {
          await forgot(server, email.trim());
          setMessage('If that account exists, a reset link has been emailed.');
        })} />}
        <Line muted>Use the address of your My365Days server.</Line>
      </Card>
    </Screen>
  );
}
