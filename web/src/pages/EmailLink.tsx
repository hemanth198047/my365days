import { useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import { api, setTokens } from '../api';
import { Err, Field } from '../ui';

/** Landing page for links sent by email. Nothing happens until the button is pressed. */
export default function EmailLink() {
  const reset = location.pathname === '/reset';
  const token = location.hash.slice(1);
  const [password, setPassword] = useState('');
  const send = useMutation({
    mutationFn: () => api(reset ? '/auth/reset' : '/auth/verify', 'POST', reset ? { token, password } : { token }),
    onSuccess: () => { if (reset) setTokens(null); },
  });
  return (
    <form className="auth" onSubmit={(e) => { e.preventDefault(); send.mutate(); }}>
      <h1>{reset ? 'New password' : 'Confirm your email'}</h1>
      {send.isSuccess ? <p role="status">{reset ? 'Password changed.' : 'Email confirmed.'} <a href="/">Continue</a></p> : <>
        {reset && <Field label="New password (10 characters or more)"><input type="password" autoComplete="new-password" minLength={10} maxLength={72} required value={password} onChange={(e) => setPassword(e.target.value)} /></Field>}
        <button className="primary" disabled={!token || send.isPending}>{reset ? 'Set password' : 'Confirm'}</button>
        <Err e={send.error} />
      </>}
    </form>
  );
}
