"use client";

import Link from "next/link";
import { useState } from "react";
import Header from "../../components/header";
import Footer from "../../components/footer";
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
      setError("Open the complete link from your Kadevia email.");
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
    <>
      <Header />
      <main className="market work">
        <div className="panel">
          <span className="account-badge">Newsletter</span>
          <h1>{label}</h1>
          {done ? (
            <p role="status">{confirm ? "Your subscription is confirmed." : "You are unsubscribed."}</p>
          ) : (
            <>
              <p>{confirm ? "Receive Kadevia newsletter updates by email." : "Stop receiving Kadevia newsletter updates."}</p>
              <button type="button" onClick={submit} disabled={pending}>
                {pending ? "Submitting..." : label}
              </button>
              {error && <p role="alert">{error}</p>}
            </>
          )}
          <div style={{ marginTop: "1.25rem" }}>
            <Link href="/">Back to Kadevia</Link>
          </div>
        </div>
      </main>
      <Footer />
    </>
  );
}
