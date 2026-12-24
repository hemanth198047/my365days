/** Display choices, kept in this browser only. */
export const CHOICES = {
  theme: ['light', 'dark', 'youth', 'professional'],
  size: ['normal', 'large', 'larger'],
  motion: ['system', 'reduced'],
  layout: ['full', 'minimal'],
} as const;
export type Choice = keyof typeof CHOICES;

export function read(key: Choice): string {
  try {
    const v = localStorage.getItem(`my365.${key}`);
    if (v && (CHOICES[key] as readonly string[]).includes(v)) return v;
  } catch { /* preference only */ }
  return key === 'theme' && matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : CHOICES[key][0];
}

export function choose(key: Choice, value: string) {
  document.documentElement.dataset[key] = value;
  try { localStorage.setItem(`my365.${key}`, value); } catch { /* preference only */ }
}

export function applyAll() {
  (Object.keys(CHOICES) as Choice[]).forEach((k) => { document.documentElement.dataset[k] = read(k); });
}
