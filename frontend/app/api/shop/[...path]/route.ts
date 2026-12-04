import { isIP } from "node:net";
import { NextRequest, NextResponse } from "next/server";

const backend = process.env.BACKEND_API_URL || process.env.NEXT_PUBLIC_API_URL || "http://localhost:8080";
const access = "kadevia_access";
const refresh = "kadevia_refresh";

async function proxy(req: NextRequest, ctx: { params: Promise<{ path: string[] }> }) {
  const { path } = await ctx.params;
  if (path.some(part => !/^[a-zA-Z0-9_-]+$/.test(part))) return new Response(null, { status: 400 });
  const origin = process.env.PUBLIC_ORIGIN || req.nextUrl.origin;
  if (req.method !== "GET" && req.headers.get("origin") !== origin)
    return NextResponse.json({ detail: "Invalid request origin." }, { status: 403 });

  const route = path.join("/");
  const sessionAction = req.method === "POST" && ["auth/login", "auth/refresh", "auth/logout"].includes(route);
  if (route === "auth/refresh" && !req.cookies.has(refresh))
    return NextResponse.json({detail:"Sign in to continue."}, {status:401});
  const headers = new Headers({ Accept: "application/json" });
  // Enable only behind an ingress that strips incoming copies and sets a single verified IP.
  const trustedHeader = process.env.TRUSTED_CLIENT_IP_HEADER;
  const ip = trustedHeader ? req.headers.get(trustedHeader) : null;
  if (ip && isIP(ip)) headers.set("X-Forwarded-For", ip);
  const token = req.cookies.get(access)?.value;
  if (token) headers.set("Authorization", "Bearer " + token);
  const key = req.headers.get("Idempotency-Key");
  if (key) headers.set("Idempotency-Key", key);
  if (route === "users/me" && !token && !req.cookies.has(refresh))
    return NextResponse.json({detail:"Sign in to continue."}, {status:401});
  let body: string | undefined;
  if (sessionAction && route !== "auth/login") {
    body = JSON.stringify({refreshToken:req.cookies.get(refresh)?.value || ""});
  } else if (req.body) {
    // Count streamed bytes too. A chunked upload can omit Content-Length.
    const reader = req.body.getReader();
    const chunks: Uint8Array[] = [];
    let total = 0;
    while (true) {
      const {done,value} = await reader.read();
      if (done) break;
      total += value.byteLength;
      if (total > 1048576) {
        await reader.cancel();
        return NextResponse.json({detail:"Request too large."}, {status:413});
      }
      chunks.push(value);
    }
    body = Buffer.concat(chunks).toString("utf8");
  }
  if (body) headers.set("Content-Type", "application/json");
  let upstream;
  try {
    upstream = await fetch(backend + "/api/v1/" + route + req.nextUrl.search, {
      method: req.method, headers, body, cache: "no-store", redirect: "error", signal: AbortSignal.timeout(15000),
    });
  } catch {
    return NextResponse.json({ detail: "The shop service is unavailable. Please try again." }, { status: 503 });
  }
  const cookies = { httpOnly: true, secure: new URL(origin).protocol === "https:", sameSite: "lax" as const, path: "/api/shop" };
  if (sessionAction && upstream.ok && route !== "auth/logout") {
    const session = await upstream.json();
    const response = NextResponse.json({ signedIn: true }, { headers: { "Cache-Control": "no-store" } });
    response.cookies.set(access, session.accessToken, { ...cookies, maxAge: session.expiresIn });
    response.cookies.set(refresh, session.refreshToken, cookies);
    return response;
  }
  const response = new NextResponse(upstream.status === 204 ? null : upstream.body, {
    status: upstream.status, headers: { "Content-Type": upstream.headers.get("content-type") || "application/json", "Cache-Control": "no-store" },
  });
  if (sessionAction && route === "auth/logout") {
    for (const name of [access, refresh]) response.cookies.set(name, "", { ...cookies, maxAge: 0 });
  }
  return response;
}
export { proxy as GET, proxy as POST, proxy as PUT, proxy as DELETE };
