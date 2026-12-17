# Owner-only complimentary LG Digital access (review prototype)
Choose an existing verified account by its exact sign-in email and a Pro or Elite expiry (1–365 days; renew manually if appropriate). Elite is full membership access, not a Founder purchase, administrator role, or permission to trade. This does not modify anyone's Play purchase, refund, trial, or auto-renewal. No group access, account impersonation, credentials or messages.

The owner tool is operator-only and uses Firebase Application Default Credentials with authorized IAM permissions. It does not use the public /owner website credentials, an APK secret, or a Firebase session belonging to a customer. It does not enumerate users. The grant document holds only UID, tier and expiry; Firebase IAM is the sole writer. Android requests the signed-in verified user's own active grant and keeps it out of billing preferences; a cached/offline record is not accepted. Brief lease refresh occurs only while the app is started.

Example dry run (a read-only validation against the explicitly named project; replace placeholders):
```
node mining-functions/complimentary-admin.mjs grant --project YOUR_PROJECT --database YOUR_NAMED_DB --email friend@example.com --tier elite --days 30
```
Add `--apply` only after checking the exact recipient was requested. Revocation uses `revoke` with the same project, database and email; preview is the default. Neither writes to billing. No grants were issued in development.

Before deployment: run full Android CI and Firestore emulator permissions tests; verify installed device flow, billing remains separate, and entitlement disappears at expiration, revocation, sign-out and network failure. Verify current Play disclosures and policy before public promotion. An owner grant does not by itself give Google Play reviewers access to restricted login flows. The existing signed build 49 does not contain this change.
