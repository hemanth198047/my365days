import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { FormEvent, ReactNode } from 'react';
import { api } from './api';

export const useGet = <T = any,>(path: string, enabled = true) =>
  useQuery<T>({ queryKey: [path], queryFn: () => api<T>(path), enabled });

/** Runs a write, then refreshes every query so totals and lists stay consistent. */
export function useSave<V = void>(fn: (v: V) => Promise<unknown>) {
  const client = useQueryClient();
  return useMutation({ mutationFn: fn, onSuccess: () => client.invalidateQueries() });
}

export const Page = ({ title, actions, children }: { title: string; actions?: ReactNode; children: ReactNode }) => (
  <>
    <header className="page-head"><h1>{title}</h1><div className="row">{actions}</div></header>
    {children}
  </>
);

export function State({ q, empty }: { q: { isLoading: boolean; error: unknown; data?: unknown }; empty?: string }) {
  if (q.isLoading) return <p className="muted" role="status">Loading…</p>;
  if (q.error) return <p className="error" role="alert">{(q.error as Error).message}</p>;
  if (empty && Array.isArray(q.data) && q.data.length === 0) return <p className="empty">{empty}</p>;
  return null;
}

export const Err = ({ e }: { e: unknown }) => (e ? <p className="error" role="alert">{(e as Error).message}</p> : null);

/** Reads named form fields. Empty strings become null. */
export function formData(e: FormEvent<HTMLFormElement>): Record<string, any> {
  e.preventDefault();
  return Object.fromEntries([...new FormData(e.currentTarget)].map(([k, v]) => [k, v === '' ? null : v]));
}

export const Field = ({ label, children }: { label: string; children: ReactNode }) => (
  <label className="field"><span>{label}</span>{children}</label>
);

export const hm = (min: number) => `${String(Math.floor(min / 60) % 24).padStart(2, '0')}:${String(min % 60).padStart(2, '0')}`;
export const toMin = (time: string) => { const [h, m] = time.split(':').map(Number); return h * 60 + m; };
export const iso = (d: Date) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
export const addDays = (day: string, n: number) => { const d = new Date(day + 'T12:00'); d.setDate(d.getDate() + n); return iso(d); };
export const nice = (s: string) => s.charAt(0) + s.slice(1).toLowerCase().replace(/_/g, ' ');

export function tone(category: string) {
  const c = category.toLowerCase();
  if (c.includes('sleep')) return 'sleep';
  if (c.includes('second income') || c.includes('software')) return 'side';
  if (c.includes('official') || c.includes('school')) return 'work';
  if (c.includes('learn') || c.includes('study')) return 'learn';
  if (c.includes('shop') || c.includes('store')) return 'biz';
  if (c.includes('family') || c.includes('dinner')) return 'family';
  if (c.includes('health') || c.includes('lunch') || c.includes('meal')) return 'health';
  return 'other';
}

/** Lets the server refuse a change made from a copy that is out of date. */
export const seen = (row: { updatedAt?: string }) => (row.updatedAt ? `?seen=${encodeURIComponent(row.updatedAt)}` : '');
