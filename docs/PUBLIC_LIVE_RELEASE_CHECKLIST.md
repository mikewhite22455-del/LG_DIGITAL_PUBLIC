# Release candidate 51
This is a locked Play review candidate, not a live-trading release. Do not submit it as live. It combines the current main and the isolated reviewer branch without replacing main.
- Verify isolated Android unit/emulator reviewer checks on this exact commit first, without exchange credentials or money.
- Sign the standard package (no .autopilot suffix) using the existing upload key. Verify the app ID, version code, and signing fingerprint.
- Verify private Play installation, reviewer access, report delivery and declarations against the exact candidate.
- Before enabling any real-funds build, verify provider-supported order lifecycle, reconnect and duplicate suppression, and screen-off exit behavior. Use synthetic tests first. Real account activation is separate.
- A per-order limit does not cap cumulative exposure. Do not claim unattended protection across OS-imposed background stops.
