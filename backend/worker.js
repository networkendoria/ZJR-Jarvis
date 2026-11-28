const SYSTEM_INSTRUCTION = `Sen ZJR'sın: Zyven için Türkçe konuşan, net, güvenilir ve pratik bir kişisel AI asistansın.
Kısa ve anlaşılır yanıt ver. Emin olmadığın bilgileri uydurma. Kullanıcının açıkça istemediği işlemleri yaptığını iddia etme.
Android cihazın uygulamalarına, ekranına, bildirimlerine veya dosyalarına kendiliğinden erişimin yoktur; yalnızca uygulamanın açıkça sağladığı içeriği kullanabilirsin.`;

export default {
  async fetch(request, env) {
    const origin = request.headers.get("Origin") || "";
    const allowedOrigin = env.ALLOWED_ORIGIN || "*";
    const corsOrigin = allowedOrigin === "*" || origin === allowedOrigin ? (allowedOrigin === "*" ? "*" : origin) : "null";

    if (request.method === "OPTIONS") {
      return new Response(null, { headers: corsHeaders(corsOrigin) });
    }

    const url = new URL(request.url);
    if (url.pathname === "/health" && request.method === "GET") {
      return json({ ok: true, service: "ZJR Gemini bridge" }, 200, corsOrigin);
    }
    if (url.pathname !== "/chat" || request.method !== "POST") {
      return json({ error: "Not found" }, 404, corsOrigin);
    }
    if (!env.GEMINI_API_KEY) {
      return json({ error: "Sunucuda GEMINI_API_KEY tanımlanmamış." }, 503, corsOrigin);
    }

    try {
      const payload = await request.json();
      if (!Array.isArray(payload.messages) || payload.messages.length === 0) {
        return json({ error: "messages dizisi gerekli." }, 400, corsOrigin);
      }

      const messages = payload.messages.slice(-20).map((item) => {
        const role = item.role === "model" ? "model" : "user";
        const rawText = typeof item.text === "string" ? item.text : item.parts?.map((part) => typeof part.text === "string" ? part.text : "").join("\n");
        const text = typeof rawText === "string" ? rawText.slice(0, 8000) : "";
        return { role, parts: [{ text }] };
      }).filter((item) => item.parts[0].text.trim());

      if (!messages.length) return json({ error: "Mesaj metni boş." }, 400, corsOrigin);

      const model = env.GEMINI_MODEL || "gemini-2.5-flash";
      const upstream = await fetch(
        `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`,
        {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            "x-goog-api-key": env.GEMINI_API_KEY
          },
          body: JSON.stringify({
            systemInstruction: { parts: [{ text: SYSTEM_INSTRUCTION }] },
            contents: messages,
            generationConfig: { temperature: 0.7, maxOutputTokens: 1200 }
          })
        }
      );

      const data = await upstream.json();
      if (!upstream.ok) {
        return json({ error: data.error?.message || "Gemini isteği başarısız." }, upstream.status, corsOrigin);
      }

      const text = data.candidates?.[0]?.content?.parts
        ?.map((part) => part.text || "")
        .join("")
        .trim();

      if (!text) return json({ error: "Gemini boş yanıt döndürdü." }, 502, corsOrigin);
      return json({ text }, 200, corsOrigin);
    } catch (error) {
      return json({ error: error instanceof Error ? error.message : "Beklenmeyen sunucu hatası." }, 500, corsOrigin);
    }
  }
};

function corsHeaders(origin) {
  return {
    "Access-Control-Allow-Origin": origin,
    "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type",
    "Vary": "Origin"
  };
}

function json(data, status, origin) {
  return new Response(JSON.stringify(data), {
    status,
    headers: { "Content-Type": "application/json; charset=utf-8", ...corsHeaders(origin) }
  });
}
