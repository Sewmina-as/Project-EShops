"use client";

import React, { useState } from "react";
import { ApiError, subscribeToNewsletter } from "../lib/api";
import { Mail, CheckCircle2 } from "lucide-react";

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
    <section className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8 py-5" aria-label="Newsletter subscription">
      <div className="rounded-2xl bg-[#f4effe] border border-purple-100 p-6 sm:p-8 md:py-10">
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-6">
          {/* Left info with Mail icon */}
          <div className="flex items-center gap-4 sm:gap-5">
            <div className="flex h-14 w-14 shrink-0 items-center justify-center rounded-xl bg-white text-[#6936d1] shadow-2xs border border-purple-100">
              <Mail className="h-7 w-7 stroke-[1.8]" />
            </div>
            <div>
              <h3 className="text-xl sm:text-2xl font-bold text-slate-900">
                Get the Latest Updates
              </h3>
              <p className="text-sm text-slate-600 mt-1">
                Subscribe to our newsletter for exclusive offers and new arrivals.
              </p>
            </div>
          </div>

          {/* Right form */}
          <div className="w-full md:max-w-md">
            {isSubscribed ? (
              <div className="flex items-center gap-2 rounded-xl bg-purple-100/70 p-3.5 text-purple-900 border border-purple-200">
                <CheckCircle2 className="h-5 w-5 text-purple-700 shrink-0" />
                <span className="text-sm font-semibold">
                  Subscription request received. Confirmation is required to receive updates.
                </span>
              </div>
            ) : (
              <form onSubmit={handleSubmit} className="flex flex-col sm:flex-row gap-2.5">
                <div className="relative flex-1">
                  <input
                    aria-label="Email address"
                    required
                    maxLength={254}
                    disabled={pending}
                    type="email"
                    value={email}
                    onChange={(e) => {
                      setEmail(e.target.value);
                      if (error) setError("");
                    }}
                    placeholder="Enter your email address"
                    className="w-full rounded-xl border border-purple-200 bg-white px-4 py-3 text-sm text-slate-900 placeholder-slate-400 focus:border-[#6936d1] focus:outline-hidden shadow-2xs"
                  />
                  {error && (
                    <span role="alert" className="block mt-1 text-xs text-red-600 font-medium">
                      {error}
                    </span>
                  )}
                </div>
                <button
                  disabled={pending}
                  type="submit"
                  className="rounded-xl bg-[#6936d1] px-6 py-3 text-sm font-semibold text-white transition-all hover:bg-[#5b2ec0] hover:shadow-md cursor-pointer shrink-0"
                >
                  {pending ? "Submitting..." : "Subscribe"}
                </button>
              </form>
            )}
          </div>
        </div>
      </div>
    </section>
  );
}
