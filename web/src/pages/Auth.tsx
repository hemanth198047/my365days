import { useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import { api, setTokens } from '../api';
import { Err, Field, formData } from '../ui';

function Forgot() {
  const [open, setOpen] = useState(false);
  const [email, setEmail] = useState('');
  const send = useMutation({ mutationFn: () => api<{ available: boolean }>('/auth/forgot', 'POST', { email }) });
  if (!open) return <button type="button" className="link" onClick={() => setOpen(true)}>Forgot password?</button>;
  return (
    <div className="panel">
      <Field label="Your email"><input type="email" value={email} onChange={(e) => setEmail(e.target.value)} autoComplete="email" /></Field>
      <button type="button" disabled={!email || send.isPending} onClick={() => send.mutate()}>Email me a reset link</button>
      {send.data && <p role="status">{send.data.available ? 'If that address has an account, a link is on its way.' : 'Email is not set up on this server. Ask the person who runs it.'}</p>}
      <Err e={send.error} />
    </div>
  );
}

export default function Auth() {
  const [register, setRegister] = useState(false);
  const submit = useMutation({
    mutationFn: async (body: Record<string, any>) =>
      setTokens(await api(register ? '/auth/register' : '/auth/login', 'POST',
        { ...body, timezone: Intl.DateTimeFormat().resolvedOptions().timeZone })),
  });
  return (
    <form className="auth" onSubmit={(e) => submit.mutate(formData(e))}>
      <h1>My365Days</h1>
      <p className="muted">{register ? 'Create your private planner.' : 'Sign in to your planner.'}</p>
      {register && <Field label="Name"><input name="displayName" required autoComplete="name" /></Field>}
      <Field label="Email"><input name="email" type="email" required autoComplete="email" /></Field>
      <Field label={register ? 'Password (10 characters or more)' : 'Password'}>
        <input name="password" type="password" required minLength={register ? 10 : 1} autoComplete={register ? 'new-password' : 'current-password'} />
      </Field>
      <Err e={submit.error} />
      {!register && <Forgot />}
      <button className="primary" disabled={submit.isPending}>{register ? 'Create account' : 'Sign in'}</button>
      <button type="button" className="link" onClick={() => { setRegister(!register); submit.reset(); }}>
        {register ? 'I already have an account' : 'Create an account'}
      </button>
    </form>
  );
}
