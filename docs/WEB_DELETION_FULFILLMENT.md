# Web account/data-deletion requests — proposed operator procedure

**Approval draft. No message sent, account deleted or mailbox setting changed by preparing this procedure.** The public page generates a local email draft to `lyle.gough@lg-digital.ca`; the sender must actually send it. Verify the mailbox and any app support alias before certifying the request path. The latest delivery evidence is not a successful mailbox test.

1. Confirm receipt and requested scope. Verify ownership through the account's existing contact/sign-in information. Do not request exchange API keys, passwords, private wallet keys or an unnecessarily broad identity document.
2. Resolve the exact Firebase UID in the intended project. Do not delete an account based on a display name alone. Record a minimal internal reference, scope and fulfillment status without copying unnecessary profile/report content.
3. For **cloud-sync-only**, remove that UID's requested paper portfolio, alerts, strategies and watchlists, plus the workspace profile as appropriate. Keep Firebase Auth and the membership entitlement active. Explain that signing in/syncing again can create fresh records. Do not delete a Google Account or exchange account.
4. For **full account deletion**, remove the UID's synced collections, profile and complimentary-membership record, then the Firebase Auth account. Confirm each stage. If a stage fails, report the outstanding stage and retry; do not send a complete-deletion confirmation prematurely. A server request cannot erase exported files or local data on an unconnected device.
5. Handle a request about an AI moderation report separately. These records have random report IDs without an attached account UID; an excerpt can still contain personal data. Use the narrowest details needed to identify the requested report. The approved TTL plan governs routine expiry, and any necessary security/legal retention must be explained.
6. Clarify that deleting LG Digital does not cancel a Google Play subscription or delete Google's transaction records, the user's Google Account, or records held independently by an exchange/mining provider. Provide the relevant provider route when needed.
7. Confirm the actual outcome and any legitimate retained categories. Keep only the minimal record needed to document fulfillment and necessary legal/security obligations; do not claim a fixed 48-hour SLA that operations have not adopted.

Before the Data Safety cloud-only deletion answer is submitted, verify this procedure with a dedicated synthetic account and a scoped, explicitly authorized request. An empty form, a prepared draft or source code alone is not an end-to-end receipt/fulfillment test.

[Google's account and associated-data deletion requirements](https://support.google.com/googleplay/android-developer/answer/13327111?hl=en)
