import { Link } from 'react-router-dom';
import { useGet } from '../ui';

export default function FirstRun() {
  const q = useGet('/onboarding');
  if (!q.data || q.data.done) return null;
  return <p className="panel">New here? <Link to="/start">Set up your routine and goals</Link> in a few minutes.</p>;
}
