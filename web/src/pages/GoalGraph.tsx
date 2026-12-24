import { useQueries } from '@tanstack/react-query';
import { api } from '../api';

const W = 190, H = 44, GAP_X = 50, GAP_Y = 12;

/** The goal tree left to right, with dashed arrows from a goal to what it depends on. */
export default function GoalGraph({ goals }: { goals: any[] }) {
  const extras = useQueries({ queries: goals.slice(0, 60).map((g) => ({ queryKey: [`/goals/${g.id}/extras`], queryFn: () => api<any>(`/goals/${g.id}/extras`) })) });
  const ids = new Set(goals.map((g) => g.id));
  const at = new Map<string, { x: number; y: number }>();
  let row = 0;
  const lay = (g: any, depth: number) => {
    const kids = goals.filter((k) => k.parentId === g.id);
    const first = row;
    kids.forEach((k) => lay(k, depth + 1));
    if (!kids.length) row++;
    at.set(g.id, { x: depth * (W + GAP_X), y: ((first + row - 1) / 2) * (H + GAP_Y) });
  };
  goals.filter((g) => !ids.has(g.parentId)).forEach((g) => lay(g, 0));
  const width = Math.max(W, ...[...at.values()].map((p) => p.x + W)), height = Math.max(H, row * (H + GAP_Y));
  return (
    <div className="panel" style={{ overflow: 'auto' }}>
      <p className="muted">Solid lines join a goal to its steps. Dashed arrows point to what a goal depends on.</p>
      <svg width={width + 4} height={height + 4} role="img" aria-label="Goal tree and dependencies">
        <defs><marker id="dep" markerWidth="8" markerHeight="8" refX="7" refY="4" orient="auto"><path d="M0,0 L8,4 L0,8 z" fill="currentColor" /></marker></defs>
        {goals.map((g) => {
          const a = at.get(g.parentId), b = at.get(g.id);
          return a && b ? <path key={g.id} d={`M${a.x + W},${a.y + H / 2} C${a.x + W + GAP_X / 2},${a.y + H / 2} ${b.x - GAP_X / 2},${b.y + H / 2} ${b.x},${b.y + H / 2}`} fill="none" stroke="currentColor" opacity={0.35} /> : null;
        })}
        {goals.slice(0, 60).flatMap((g, i) => (extras[i]?.data?.dependsOn ?? []).map((d: any) => {
          const a = at.get(g.id), b = at.get(d.id);
          return a && b ? <line key={g.id + d.id} x1={a.x + W / 2} y1={a.y + (b.y > a.y ? H : 0)} x2={b.x + W / 2} y2={b.y + (b.y > a.y ? 0 : H)} stroke="currentColor" strokeDasharray="5 4" markerEnd="url(#dep)" /> : null;
        }))}
        {goals.map((g) => {
          const p = at.get(g.id);
          return p ? <g key={g.id} transform={`translate(${p.x + 1},${p.y + 1})`}>
            <title>{`${g.title}: ${g.progress}%`}</title>
            <rect width={W} height={H} rx="8" fill="none" stroke="currentColor" opacity={g.status === 'ACHIEVED' ? 1 : 0.5} />
            <rect x="8" y={H - 9} width={(W - 16) * (g.progress / 100)} height="4" rx="2" fill="var(--accent, #0f766e)" />
            <text x="8" y="19" fill="currentColor" fontSize="12">{g.title.length > 28 ? g.title.slice(0, 27) + '…' : g.title}</text>
          </g> : null;
        })}
      </svg>
    </div>
  );
}
