import * as Speech from 'expo-speech';
import { useEffect, useState } from 'react';
import { TextInput, View } from 'react-native';
import { change } from '../api';
import { Chips } from '../form';
import { Button, Card, Line, Screen, styles, useData } from '../ui';

const COMMANDS: [string, string][] = [['today', 'My day'], ['next', 'Next 30 minutes'], ['neglected', 'Neglected goals'], ['lighter', 'A lighter day'], ['week', 'Weekly recap']];

function Answer({ command }: { command: string }) {
  const q = useData<{ lines: string[] }>(`/coach/${command}`);
  return <Card>{!!q.note && <Line muted>{q.note}</Line>}{q.data?.lines.map((l) => <Line key={l}>{l}</Line>)}</Card>;
}

/** Answers from the records themselves; no AI provider is needed. */
function Quick() {
  const [command, setCommand] = useState('');
  return (
    <>
      <Chips options={COMMANDS.map(([value, label]) => ({ value, label }))} value={command} onChange={setCommand} />
      {!!command && <Answer key={command} command={command} />}
    </>
  );
}

export default function Coach() {
  const status = useData<any>('/ai');
  const messages = useData<any[]>('/ai/messages');
  const [text, setText] = useState('');
  const [problem, setProblem] = useState('');
  const [waiting, setWaiting] = useState(false);
  useEffect(() => () => { Speech.stop(); }, []);
  const send = async () => {
    const message = text.trim();
    if (!message || waiting) return;
    setWaiting(true);
    setProblem('');
    try {
      const result = await change('/ai/chat', 'POST', { message });
      if (result === 'queued') setProblem('You are offline. The message will be sent later.');
      setText('');
      await messages.reload();
    } catch (e) {
      setProblem((e as Error).message);
    } finally {
      setWaiting(false);
    }
  };
  return (
    <Screen title="Coach" note={problem || messages.note} busy={messages.busy} onRefresh={messages.reload}>
      <Quick />
      {status.data && !status.data.configured && <Line muted>No AI provider is set up on this server.</Line>}
      {status.data?.configured && <>
        <Line muted>What the coach may read is chosen in the web app.</Line>
        {messages.data?.map((m) => <Card key={m.id}>
          <Line muted>{m.role === 'user' ? 'You' : 'Coach'}</Line>
          <Line>{m.content}</Line>
          {m.role !== 'user' && <View style={styles.row}><Button label="Read aloud" quiet onPress={() => { Speech.stop(); Speech.speak(m.content); }} /></View>}
        </Card>)}
        <TextInput style={styles.input} value={text} onChangeText={setText} multiline placeholder="Ask your coach" accessibilityLabel="Message to coach" />
        <Button label={waiting ? 'Thinking…' : 'Send'} onPress={send} />
      </>}
    </Screen>
  );
}
