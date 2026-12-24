# Workbook analysis
Source: the family template and one personalised plan (neither is committed). Both have 19 sheets.

| Sheet | Content | Mechanism |
|---|---|---|
| Dashboard | Year totals, 12 monthly rows | SUM and COUNTIF over fixed Daily Plan row ranges; net = revenue − expense |
| Setup | Profile, year, name, time zone, assumptions | Profile drop-down drives hourly sheets in the template |
| Year Goals | 12 monthly rows and annual priorities | Manual text |
| Daily Plan | 365 rows: priorities, planned and actual values, status | Status list: Complete, Partial, Skipped, Rest / leave |
| Weekly Review | 53 weeks (first and last are partial) | SUMIFS over Daily Plan |
| Routines | 4 profiles × weekday/weekend × 24 hours | Source for INDEX/MATCH |
| Focus Hour | 60 one-minute steps | Manual own-action column |
| Jan–Dec | 8,760 hourly rows | Status list: Complete, Partial, Skipped, Rescheduled |

## Template versus personalised plan
- The template computes hourly activities with `INDEX(Routines, hour, MATCH(profile))`; the personalised plan stores fixed text per date.
- The personalised Daily Plan adds extra streams (priority, planned hours and actual hours per stream).
- Its Dashboard adds a monthly income target with a share per month, and planned versus actual hours per stream.

## Limitations and inconsistencies
1. Dashboard month ranges are hard-coded row numbers, so inserting a row silently breaks totals. The app aggregates by date.
2. "Days logged" counts only rows with a status; hours entered without a status are not counted as a logged day.
3. Both status lists differ (Rest / leave versus Rescheduled). The app keeps each in its own place.
4. The year is fixed to 2027. The app works for any year.
5. Template formula results can be empty or stale when the profile is Blank. The importer recomputes from the Routines sheet.
6. Hourly rows cannot express half hours, so split hours are described in text.
7. The workbook has no overlap, sleep or workload checks.
