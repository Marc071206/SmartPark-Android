// Supabase Edge Function: ranks parking lots with Claude.
//
// Deploy:
//   supabase secrets set ANTHROPIC_API_KEY=<your key>
//   supabase functions deploy ai-recommend
//
// The API key lives only on the server as a Supabase secret; the Android app
// never sees it. The app sends the candidate lots (with fees it has already
// calculated) and gets back an ordered list of lot ids plus a short reason
// for each.

import Anthropic from "npm:@anthropic-ai/sdk";

const client = new Anthropic(); // reads ANTHROPIC_API_KEY from the environment

const SYSTEM_PROMPT = `You are the parking recommendation engine of SmartPark, a parking app.
Rank the candidate parking lots from best to worst for this driver.

Weigh, in context:
- estimated fee for the planned duration (cheaper is better, but a few cents rarely matter);
- distance from the driver (closer is better, especially for short stays);
- availability (a lot that is almost full is risky: the slot may be gone on arrival; a full lot should go last);
- the driver's habits: lots they used before are familiar and may be preferred;
- the driver type (student, senior, resident, guest) and planned duration.

Return every candidate lot exactly once, using the ids given.
For each lot write one short reason (max 15 words, English) that a driver would find useful,
mentioning the concrete trade-off (e.g. "Cheapest option and only 0.4 km away, plenty of slots").`;

const OUTPUT_SCHEMA = {
  type: "object",
  properties: {
    ranking: {
      type: "array",
      items: {
        type: "object",
        properties: {
          id: { type: "string" },
          reason: { type: "string" },
        },
        required: ["id", "reason"],
        additionalProperties: false,
      },
    },
  },
  required: ["ranking"],
  additionalProperties: false,
};

interface CandidateLot {
  id: string;
  name: string;
  zone: string;
  distanceKm: number;
  estimatedFee: number;
  availableSlots: number;
  totalSlots: number;
}

interface RecommendRequest {
  plannedHours: number;
  userType: string;
  recentLotIds: string[];
  lots: CandidateLot[];
}

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

Deno.serve(async (req) => {
  if (req.method !== "POST") return json({ error: "POST only" }, 405);

  let input: RecommendRequest;
  try {
    input = await req.json();
  } catch {
    return json({ error: "Invalid JSON body" }, 400);
  }
  if (!Array.isArray(input.lots) || input.lots.length === 0) {
    return json({ ranking: [] });
  }

  const now = new Date().toLocaleString("en-GB", { timeZone: "Asia/Kuala_Lumpur" });
  const userMessage = JSON.stringify({
    currentTime: now,
    plannedHours: input.plannedHours,
    driverType: input.userType,
    recentlyUsedLotIds: input.recentLotIds ?? [],
    candidates: input.lots,
  });

  try {
    const response = await client.beta.messages.create({
      model: "claude-opus-5-5",
      max_tokens: 4000,
      // Ranking a short list is a simple task: low effort keeps latency down.
      output_config: {
        effort: "low",
        format: { type: "json_schema", schema: OUTPUT_SCHEMA },
      },
      // If the model declines, the API retries on a fallback model in the same call.
      betas: ["server-side-fallback-2026-07-01"],
      fallbacks: "default",
      system: SYSTEM_PROMPT,
      messages: [{ role: "user", content: userMessage }],
    });

    if (response.stop_reason === "refusal" || response.stop_reason === "max_tokens") {
      return json({ error: `Model stopped: ${response.stop_reason}` }, 502);
    }

    const text = response.content.find((b) => b.type === "text");
    if (!text || text.type !== "text") return json({ error: "No model output" }, 502);

    const parsed = JSON.parse(text.text) as { ranking: { id: string; reason: string }[] };

    // Keep only known ids, drop duplicates, and append anything the model missed.
    const known = new Set(input.lots.map((l) => l.id));
    const seen = new Set<string>();
    const ranking = parsed.ranking.filter((r) => known.has(r.id) && !seen.has(r.id) && seen.add(r.id));
    for (const lot of input.lots) {
      if (!seen.has(lot.id)) ranking.push({ id: lot.id, reason: "" });
    }

    return json({ ranking });
  } catch (error) {
    if (error instanceof Anthropic.RateLimitError) {
      return json({ error: "Rate limited" }, 429);
    } else if (error instanceof Anthropic.APIError) {
      return json({ error: `Claude API error ${error.status}` }, 502);
    }
    return json({ error: String(error) }, 500);
  }
});
