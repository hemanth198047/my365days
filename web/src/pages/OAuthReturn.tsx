import { useEffect, useRef } from 'react';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import { api } from '../api';
import { Err, Page, useSave } from '../ui';

export default function OAuthReturn() {
  const { provider } = useParams();
  const [params] = useSearchParams();
  const finish = useSave(() => api(`/connections/${encodeURIComponent(provider!)}/finish`, 'POST', { code: params.get('code'), state: params.get('state') }));
  const started = useRef(false);
  useEffect(() => { if (!started.current && params.get('code')) { started.current = true; finish.mutate(); } }, []);
  return (
    <Page title="Connecting">
      {!params.get('code') && <p>The service did not grant access.</p>}
      {finish.isPending && <p role="status">Finishing…</p>}
      {finish.isSuccess && <p role="status">Connected.</p>}
      <Err e={finish.error} />
      <Link to="/connect">Back to connections</Link>
    </Page>
  );
}
