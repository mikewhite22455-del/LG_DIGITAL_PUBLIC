/* Operator only. Application Default Credentials stay on the operator's computer. */
import { pathToFileURL } from "node:url";
import { parseArgs } from "node:util";

export const MAX_DAYS = 365;

export function parseRequest(argv) {
  const { values: v, positionals } = parseArgs({ args: argv, allowPositionals: true, options: {
    project: { type: "string" }, database: { type: "string" }, email: { type: "string" },
    tier: { type: "string" }, days: { type: "string" }, apply: { type: "boolean" }
  }});
  const [action] = positionals;
  if (positionals.length !== 1 || !["grant", "revoke"].includes(action) ||
      !/^[a-z][a-z0-9-]{4,29}$/.test(v.project ?? "") ||
      !/^[a-z][a-z0-9-]{3,62}$/.test(v.database ?? "") ||
      !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(v.email ?? "") || v.email.length > 254) {
    throw new Error("Supply grant or revoke, explicit --project and --database, and one --email.");
  }
  const days = Number(v.days);
  if (action === "grant" && (!["pro", "elite"].includes(v.tier) || !/^[0-9]+$/.test(v.days ?? "") ||
      !Number.isInteger(days) || days < 1 || days > MAX_DAYS)) {
    throw new Error("Grant requires --tier pro|elite and --days 1–365.");
  }
  if (action === "revoke" && (v.tier !== undefined || v.days !== undefined)) {
    throw new Error("Revoke does not accept a tier or duration.");
  }
  return { action, project: v.project, database: v.database, email: v.email.toLowerCase(),
    tier: v.tier, days, apply: v.apply === true };
}

export async function run(request, services) {
  const { user, ref, now, timestamp } = services;
  const account = await user(request.email);
  if (account.disabled || !account.emailVerified || account.email?.toLowerCase() !== request.email) {
    throw new Error("The exact recipient must have an active, verified LG Digital account.");
  }
  const expiry = request.action === "grant" ? now() + request.days * 86_400_000 : null;
  const document = ref(account.uid);
  if (request.apply) {
    if (request.action === "grant") {
      await document.set({ uid: account.uid, tier: request.tier, expiresAt: timestamp(expiry) });
      const result = (await document.get()).data();
      if (result?.uid !== account.uid || result?.tier !== request.tier || result?.expiresAt?.toMillis() !== expiry) {
        throw new Error("Grant read-back did not match; check current state before retrying.");
      }
    } else {
      await document.delete();
      if ((await document.get()).exists) throw new Error("Revocation not confirmed; check current state.");
    }
  }
  return { action: request.action, applied: request.apply, tier: request.tier,
    expiresAt: expiry === null ? null : new Date(expiry).toISOString() };
}

async function main() {
  const request = parseRequest(process.argv.slice(2));
  const [{ initializeApp, applicationDefault }, { getAuth }, { getFirestore, Timestamp }] = await Promise.all([
    import("firebase-admin/app"), import("firebase-admin/auth"), import("firebase-admin/firestore")
  ]);
  const app = initializeApp({ projectId: request.project, credential: applicationDefault() });
  const db = getFirestore(app, request.database);
  const res = await run(request, {
    user: email => getAuth(app).getUserByEmail(email),
    ref: uid => db.collection("complimentaryMemberships").doc(uid),
    now: Date.now,
    timestamp: Timestamp.fromMillis
  });
  console.log(JSON.stringify(res));
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  main().catch(error => {
    console.error(error.message);
    process.exitCode = 1;
  });
}
