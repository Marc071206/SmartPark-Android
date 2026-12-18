// Supabase Edge Function: ranks parking lots with Google Gemini.
//
// Deploy (Supabase dashboard or CLI):
//   1. Get a free API key at https://aistudio.google.com/apikey
//   2. Add it as the Edge Function secret GEMINI_API_KEY
//   3. Deploy this file as the function "ai-recommend"
// Optional secret GEMINI_MODEL overrides the model (default below).
//
// The API key lives only on the server as a Supabase secret; the Android app
// never sees it. The app sends the candidate lots (with fees it has already
// calculated) and gets back an ordered list of lot ids plus a short reason
// for each.

import { ApiError, GoogleGenAI } from "npm:@google/genai@3.11.1";

const ai = new GoogleGenAI({ apiKey: Deno.env.get("GEMINI_API_KEY") });
const MODEL = Deno.env.get("GEMINI_MODEL") ?? "gemini-3.8-flash";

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
    const response = await ai.models.generateContent({
      model: MODEL,
      contents: userMessage,
      config: {
        systemInstruction: SYSTEM_PROMPT,
        responseMimeType: "application/json",
        responseJsonSchema: OUTPUT_SCHEMA,
      },
    });

    const text = response.text;
    if (!text) return json({ error: "No model output" }, 502);

    const parsed = JSON.parse(text) as { ranking: { id: string; reason: string }[] };

    // Keep only known ids, drop duplicates, and append anything the model missed.
    const known = new Set(input.lots.map((l) => l.id));
    const seen = new Set<string>();
    const ranking = parsed.ranking.filter((r) => known.has(r.id) && !seen.has(r.id) && seen.add(r.id));
    for (const lot of input.lots) {
      if (!seen.has(lot.id)) ranking.push({ id: lot.id, reason: "" });
    }

    return json({ ranking });
  } catch (error) {
    if (error instanceof ApiError) {
      // 429 = free-tier rate limit reached; the app falls back to its formula.
      return json({ error: `Gemini API error ${error.status}: ${error.message}` }, error.status === 429 ? 429 : 502);
    }
    return json({ error: String(error) }, 500);
  }
});
