"use client";

import Link from "next/link";
import Image from "next/image";
import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { ArrowRight, Sparkles } from "lucide-react";
import Header from "../components/header";
import Footer from "../components/footer";
import { useAuth } from "../context/auth-context";
import { accountDestination } from "../lib/account-navigation";

export default function LoginPage() {
  const { login, register, isAuthenticated, isLoading } = useAuth();
  const router = useRouter();
  const [creating, setCreating] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;
    const form = new FormData(event.currentTarget);
    const email = String(form.get("email")).trim();
    const password = String(form.get("password"));
    setError("");
    setBusy(true);
    try {
      if (creating) await register({ fullName: String(form.get("fullName")).trim(), email, password });
      else await login({ email, password });
      router.replace(accountDestination(new URLSearchParams(window.location.search).get("next")));
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "We couldn’t complete that request. Please try again.");
    } finally {
      setBusy(false);
    }
  }

  return <><Header/><main className="market account-entry">
    <div className="account-photo">
      <Image src="/studio-campaign.webp" fill sizes="(max-width: 700px) 0px, 45vw" alt=""/>
      <div className="account-photo-caption">
        <span><Sparkles size={13}/> Kadevia Marketplace</span>
        <h2>Shop independent studios across Sri Lanka.</h2>
        <p>Track deliveries, save your favorite finds, and pay securely in LKR.</p>
      </div>
    </div>
    <section className="account-form panel">
      {isLoading ? <p role="status">Checking your session…</p> : isAuthenticated ? <>
        <h1>Your account</h1><p>You are currently signed in to Kadevia.</p><Link className="primary" href="/settings">Open account settings</Link>
      </> : <>
        <span className="account-badge">{creating ? "Join Kadevia" : "Member Access"}</span>
        <h1>{creating ? "Create an account" : "Welcome back"}</h1>
        <p>{creating ? "Save your favorites and track orders from every store." : "Sign in to see your saved items and orders."}</p>
        <form key={String(creating)} className="fields" onSubmit={submit}>
          {creating && <label>Full name<input name="fullName" required maxLength={100} autoComplete="name" placeholder="Ada Lovelace"/></label>}
          <label>Email address<input name="email" type="email" required maxLength={254} autoComplete="email" placeholder="you@example.com"/></label>
          <label>Password<input name="password" type="password" required autoComplete={creating ? "new-password" : "current-password"}
            minLength={creating ? 10 : undefined} maxLength={creating ? 72 : undefined}
            pattern={creating ? "(?=.*[A-Za-z])(?=.*[0-9]).+" : undefined}
            aria-describedby={creating ? "password-help" : undefined} placeholder="••••••••••••"/></label>
          {creating && <small id="password-help">Use 10–72 characters, including a letter and a number.</small>}
          {error && <p role="alert">{error}</p>}
          <button disabled={busy}>{busy ? "Please wait…" : creating ? "Create account" : "Sign in"}<ArrowRight size={16}/></button>
        </form>
        <button className="account-switch" disabled={busy} onClick={()=>{setCreating(!creating);setError("");}}>
          {creating ? "Already registered? Sign in" : "New to Kadevia? Create an account"}
        </button>
      </>}
    </section>
  </main><Footer/></>;
}
