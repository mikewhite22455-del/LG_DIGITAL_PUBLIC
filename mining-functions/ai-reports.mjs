const surfaces = new Set(["advisor", "floating_advisor", "nicehash_support"]);
const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;

export function createAiReportReceiver({ verify, store }) {
  return async (req, res) => {
    res.setHeader("Cache-Control", "no-store");
    if (req.method !== "POST") return res.status(405).end();
    if (!req.is("application/json")) return res.status(415).end();
    const token = req.get("X-Firebase-AppCheck");
    if (!token || token.length > 4096) return res.status(401).end();
    if ((req.rawBody?.length ?? 0) > 16000) return res.status(413).end();
    const body = req.body;
    if (!body || typeof body !== "object" || Array.isArray(body) ||
        Object.keys(body).length !== 3) return res.status(400).end();
    const { surface, reportId, excerpt } = body;
    if (!surfaces.has(surface) || typeof reportId !== "string" || !uuid.test(reportId) ||
        typeof excerpt !== "string" || !excerpt.trim() || excerpt.length > 2500) {
      return res.status(400).end();
    }
    try {
      await verify(token);
    } catch {
      return res.status(401).end();
    }
    try {
      const status = await store({ reportId, surface, excerpt: excerpt.trim() });
      return res.status(status === "limited" ? 429 : 204).end();
    } catch {
      // Do not log report text, tokens, or other user input.
      return res.status(503).end();
    }
  };
}
