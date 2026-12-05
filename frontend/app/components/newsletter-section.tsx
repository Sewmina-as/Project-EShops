"use client";

import React, { useState } from "react";
import { ArrowRight, Sparkles } from "lucide-react";
import { ApiError, subscribeToNewsletter } from "../lib/api";

export default function NewsletterSection() {
  const [email, setEmail] = useState("");
  const [isSubscribed, setIsSubscribed] = useState(false);
  const [error, setError] = useState("");

  const [pending, setPending] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!email || !email.includes("@")) {
      setError("Please enter a valid email address.");
      return;
    }
    setError("");
    if (pending) return;
    setPending(true);
    try {
      await subscribeToNewsletter(email.trim());
      setIsSubscribed(true);
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : "Could not reach the shop. Please try again.");
    } finally {
      setPending(false);
    }
  };

  return (
    <section className="market-mail" aria-labelledby="market-mail-title">
      <div className="mail-orb" aria-hidden="true" />
      <div className="mail-copy">
        <span className="mail-eyebrow"><Sparkles size={13} /> Weekly Dispatch</span>
        <h2 id="market-mail-title">Letters from Kadevia</h2>
        <p>Get market news, seasonal drops, and independent store highlights by email.</p>
      </div>
      {isSubscribed ? <p className="mail-status" role="status">Request received. Check your inbox to confirm.</p> :
        <form onSubmit={handleSubmit}>
          <input aria-label="Email address" type="email" autoComplete="email" placeholder="Your email address"
            required maxLength={254} disabled={pending} value={email}
            onChange={event => { setEmail(event.target.value); setError(""); }}/>
          <button disabled={pending}>{pending ? "Submitting…" : <>Subscribe <ArrowRight size={15} /></>}</button>
          {error && <span role="alert">{error}</span>}
        </form>}
    </section>
  );
}
