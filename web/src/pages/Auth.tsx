import { useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import { api, setTokens } from '../api';
import { Err, Field, formData } from '../ui';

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
      <button className="primary" disabled={submit.isPending}>{register ? 'Create account' : 'Sign in'}</button>
      <button type="button" className="link" onClick={() => { setRegister(!register); submit.reset(); }}>
        {register ? 'I already have an account' : 'Create an account'}
      </button>
    </form>
  );
}
