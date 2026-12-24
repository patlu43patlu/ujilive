const b64 = (data) =>
  btoa(String.fromCharCode(...new Uint8Array(data)))
    .replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
const teks = (obj) => b64(new TextEncoder().encode(JSON.stringify(obj)));

export default {
  async fetch(request, env) {
    if (request.method !== "POST") return new Response("Metode salah", { status: 405 });

    const kode = (request.headers.get("Authorization") || "").replace(/^Bearer /, "");
    let peran = null;
    if (kode.length >= 16 && kode === env.KODE_CHILD) peran = "child";
    else if (kode.length >= 16 && kode === env.KODE_PARENT) peran = "parent";
    if (!peran) return new Response("Kode salah", { status: 401 });

    const now = Math.floor(Date.now() / 1000);
    const isi = {
      iss: env.LIVEKIT_API_KEY,
      sub: peran,
      nbf: now - 60,
      exp: now + 600,
      video: { roomJoin: true, room: "rumah", canPublish: peran === "child", canPublishData: true },
    };
    const data = teks({ alg: "HS256", typ: "JWT" }) + "." + teks(isi);
    const kunci = await crypto.subtle.importKey(
      "raw", new TextEncoder().encode(env.LIVEKIT_API_SECRET),
      { name: "HMAC", hash: "SHA-256" }, false, ["sign"],
    );
    const ttd = await crypto.subtle.sign("HMAC", kunci, new TextEncoder().encode(data));

    return Response.json(
      { url: env.LIVEKIT_URL, token: data + "." + b64(ttd) },
      { headers: { "Cache-Control": "no-store" } },
    );
  },
};
