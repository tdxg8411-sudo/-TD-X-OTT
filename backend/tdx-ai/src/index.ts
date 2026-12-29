export interface Env {
  OPENAI_API_KEY: string;
}

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type",
};

function json(data: unknown, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: { "Content-Type": "application/json; charset=utf-8", ...cors },
  });
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    if (request.method === "OPTIONS") return new Response(null, { headers: cors });
    const url = new URL(request.url);
    if (url.pathname !== "/chat" || request.method !== "POST") {
      return json({ error: "Not found" }, 404);
    }
    if (!env.OPENAI_API_KEY) return json({ error: "AI service is not configured yet." }, 503);

    let body: { message?: string };
    try { body = await request.json(); }
    catch { return json({ error: "Invalid JSON request." }, 400); }

    const message = (body.message || "").trim();
    if (!message) return json({ error: "Message is required." }, 400);
    if (message.length > 12000) return json({ error: "Message is too long." }, 413);

    const upstream = await fetch("https://api.openai.com/v1/responses", {
      method: "POST",
      headers: {
        "Authorization": `Bearer ${env.OPENAI_API_KEY}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        model: "gpt-4.1-mini",
        instructions: "You are TD X AI, a helpful assistant. Reply naturally in the language used by the user. Be honest about uncertainty and never claim actions you did not perform.",
        input: message,
      }),
    });

    const result = await upstream.json() as {
      error?: { message?: string };
      output?: Array<{ content?: Array<{ type?: string; text?: string }> }>;
    };
    if (!upstream.ok) {
      return json({ error: result.error?.message || "AI provider request failed." }, upstream.status === 429 ? 429 : 502);
    }
    const reply = (result.output || [])
      .flatMap(item => item.content || [])
      .filter(part => part.type === "output_text" && part.text)
      .map(part => part.text)
      .join("\n")
      .trim();
    if (!reply) return json({ error: "The AI returned an empty response." }, 502);
    return json({ reply });
  },
};
