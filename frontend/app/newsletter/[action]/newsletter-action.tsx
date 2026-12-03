"use client";

import Link from "next/link";
import { useState } from "react";
import { ApiError, submitNewsletterToken } from "../../lib/api";

export default function NewsletterAction({ action }: { action: "confirm" | "unsubscribe" }) {
  const [pending, setPending] = useState(false);
  const [done, setDone] = useState(false);
  const [error, setError] = useState("");
  const confirm = action === "confirm";
  const label = confirm ? "Confirm subscription" : "Unsubscribe";

  // Email scanners may open the link. Only an explicit button press consumes the token.
  async function submit() {
    const token = new URLSearchParams(window.location.search).get("token");
    if (!token) {
      setError("Open the complete link from your ShopKart email.");
      return;
    }
    setPending(true);
    setError("");
    try {
      await submitNewsletterToken(action, token);
      window.history.replaceState(null, "", window.location.pathname);
      setDone(true);
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : "Could not reach the shop. Please try again.");
    } finally {
      setPending(false);
    }
  }

  return (
    <main className="mx-auto max-w-lg px-5 py-16">
      <h1 className="text-2xl font-semibold">{label}</h1>
      {done ? (
        <p role="status" className="my-5">{confirm ? "Your subscription is confirmed." : "You are unsubscribed."}</p>
      ) : (
        <>
          <p className="my-5">{confirm ? "Receive ShopKart newsletter updates by email." : "Stop receiving ShopKart newsletter updates."}</p>
          <button type="button" onClick={submit} disabled={pending} className="rounded-lg bg-purple-700 px-4 py-2 text-white">
            {pending ? "Submitting..." : label}
          </button>
          {error && <p role="alert" className="mt-3 text-red-700">{error}</p>}
        </>
      )}
      <Link href="/" className="mt-6 block underline">Back to ShopKart</Link>
    </main>
  );
}
