# AI moderation-report retention — proposed activation plan

**Prepared for candidate 2.5.24 / 51. Not applied or deployed.** Production CLI inspection on December 16, 2026 showed no TTL field overrides in the named database. Merely writing `expiresAt` does not delete a document.

## Exact target

- Project: `gen-lang-client-0651956804`
- Database: `ai-studio-android-lg-094ea793-65d7-4a4f-b1f4-62d68fe697df`
- `aiContentReports.expiresAt`: source sets 30 days after acceptance.
- `aiContentReportQuotas.expiresAt`: source sets 48 hours; these are hourly global counters, not account histories.

The source stores reports under random UUIDs with `surface`, `excerpt`, `createdAt` and `expiresAt`. It does not attach a Firebase UID/email. The excerpt may itself contain identifying information, so these are not described as necessarily anonymous. Account deletion does not identify all such reports automatically; the privacy contact can handle a report-specific request and the retention policy bounds routine storage.

## Read-only checks before approval

Use an existing authorized operator environment; do not create credentials for this check. The commands below are documentation and were not run by this policy task.

```bash
gcloud firestore fields ttls list --project=gen-lang-client-0651956804 --database=ai-studio-android-lg-094ea793-65d7-4a4f-b1f4-62d68fe697df
```

Inspect only document IDs/timestamps and counts for the two collections, without printing excerpts or tokens. Count valid `expiresAt` timestamps, missing/invalid timestamps, and documents already expired. Verify the currently deployed report handler matches the source and targets this named database.

## Proposed changes requiring explicit approval

Enable TTL only for the two fields below. These narrow commands avoid replacing unrelated indexes or rules. Approval must acknowledge that expired documents become eligible for deletion, including old reports. Do not run `firebase deploy --force` with an empty index file to achieve this.

```bash
gcloud firestore fields ttls update expiresAt --collection-group=aiContentReports --enable-ttl --project=gen-lang-client-0651956804 --database=ai-studio-android-lg-094ea793-65d7-4a4f-b1f4-62d68fe697df
gcloud firestore fields ttls update expiresAt --collection-group=aiContentReportQuotas --enable-ttl --project=gen-lang-client-0651956804 --database=ai-studio-android-lg-094ea793-65d7-4a4f-b1f4-62d68fe697df
```

No backfill is required for documents with valid existing expiry timestamps. If a legacy report is missing expiry, propose a bounded metadata-only update to `createdAt + 30 days`, using its valid original creation timestamp. Do not extend existing retention, copy report text, or set all expiries to 30 days from migration. Missing/unreliable creation dates require an explicit operator disposition. Quota documents with missing expiry can be assessed from their validated UTC hour-bucket IDs; do not derive a timestamp from arbitrary IDs.

## Verification and publication gate

1. Re-read both policies and verify that they are enabled/active for the exact project and database.
2. Confirm valid expiry timestamps on newly accepted reports and quota documents. A real test submission is a separate authorized action; synthetic unit tests alone do not establish delivery.
3. After the service has processed expirations, inspect TTL deletion metrics or verify an approved disposable expired fixture disappears. Do not use a real user's report as a destructive test.
4. Record only policy states, aggregate counts and test results; omit report excerpts, account credentials and tokens.

Firestore TTL deletion is asynchronous. Google's documentation says expiration is not an instantaneous deletion guarantee; normal processing often completes within approximately 24 hours. Therefore the proposed public wording is **“Reports are scheduled to expire 30 days after submission; automatic deletion can complete after the expiry time.”** Do not promise exact deletion at day 30, or claim that no old reports remain before checking.

[Official TTL behavior and permissions](https://firebase.google.com/docs/firestore/ttl) · [Official TTL field configuration](https://firebase.google.com/docs/firestore/query-data/configure-indexes-json)
