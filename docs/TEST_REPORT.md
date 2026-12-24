# Test report

**Testing has started (2026-12-24) and is not finished.** The app is not production ready.

## Automated tests (`mvn test`, 35 tests)
Unit tests cover the schedule builder, routine generator, goal forecast and goal breakdown. The tests in `com.my365days.api` start the whole server against PostgreSQL (`TEST_DB_URL`, default database `my365days_test`; CI provides one):

| Test | What it shows |
|---|---|
| RouteSweepTest | every published route refuses signed-out callers; malformed input gets no server error |
| IsolationTest | another account cannot read, change or delete goals, tasks, profiles, money, records or routines it knows the ids of |
| FamilyTest | child restrictions hold, including with escaped addresses; one family cannot touch another |
| AccountTest | sign-in, single-use refresh tokens, password change, sign-in limit, deletion, repeated changes |
| PaymentTest | webhook signatures, repeats, refunds, renewals and cancellation on deletion, against a local stand-in for Razorpay |
| RecordsTest | yearly totals follow entries, repeat imports add nothing, hostile XML refused, journal text sealed |

## Browser pass
Headless Chromium, desktop width: 30 forms submitted and about 150 buttons clicked with filled-in values, looking for script errors and failed requests. This finds crashes and error responses; it does not check that each result on screen is correct.

## Found and fixed
- Escaped letters in an address got past parental controls and the sign-in limit.
- Deleting an account left a Razorpay subscription charging.
- Renewal charges had no receipt and could not be refunded.
- A late payment message could revive a cancelled subscription.
- The sign-in limit also counted ordinary account page loads.
- Uploads without a file and impossible dates caused server errors.
- Mobile: no way to delete an account; an expired session could hang sign-out.

## Not checked
Correctness of most screens, the workbook import and export with real files, reminders over time, offline behaviour, a device or emulator (mobile is type checked only), real outside services, PowerShell scripts, the backup job, accessibility, performance, leap years and time zone changes, and an independent security review.
