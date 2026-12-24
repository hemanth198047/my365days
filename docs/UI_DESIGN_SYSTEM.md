# Interface

Web styles are in `web/src/styles.css`; mobile styles in `mobile/src/ui.tsx`.

## Tokens (web)
| Token | Light | Dark |
|---|---|---|
| `--bg` | #faf8f4 | #12151c |
| `--surface` | #fff | #1a1f29 |
| `--ink` | #1d2330 | #e8e9ee |
| `--muted` | #5d6475 | #a0a6b6 |
| `--line` | #e4e0d8 | #2b3240 |
| `--accent` | #0b6e69 | #4fc2ba |
| `--danger` | #a8322b | #ff8e85 |

Category colours: `--sleep`, `--work`, `--side`, `--learn`, `--biz`, `--family`, `--health`, `--other`.

## Rules
- System font stack, 40px minimum control height on web and 44 on mobile.
- Visible focus outline; dragging has a keyboard alternative in the day view.
- Shared parts: `Page`, `State`, `Field`, `Err` (web); `Screen`, `Card`, `Button`, `Form`, `Chips` (mobile).
- Empty, loading and error states are always shown.
- Mobile is light only. Contrast and screen reader behaviour have not been audited.
