import { useState } from 'react';
import { api, setTokens } from '../api';
import { Err, formData, useSave } from '../ui';

export default function PasswordForm() {
  const [done, setDone] = useState(false);
  const change = useSave(async (v: any) => { setTokens(await api('/auth/password', 'POST', v)); setDone(true); });
  return (
    <>
      <h2>Password</h2>
      <form className="row" onSubmit={(e) => { const form = e.currentTarget; change.mutate(formData(e), { onSuccess: () => form.reset() }); }}>
        <input type="password" name="current" placeholder="Current password" aria-label="Current password" autoComplete="current-password" required />
        <input type="password" name="next" placeholder="New password (10 or more)" aria-label="New password" autoComplete="new-password" minLength={10} maxLength={72} required />
        <button>Change password</button>
      </form>
      {done && <p role="status">Password changed. Other devices will need to sign in again.</p>}
      <Err e={change.error} />
    </>
  );
}
