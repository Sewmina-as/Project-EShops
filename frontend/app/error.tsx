"use client";
import Link from "next/link";
import Header from "./components/header";
import Footer from "./components/footer";
export default function ErrorPage({reset}:{reset:()=>void}){return <><Header/><main className="market work"><div className="account-state"><span className="account-badge">Temporary Issue</span><h1>Couldn’t load this page</h1><p>The shop service may be temporarily unavailable.</p><div className="actions"><button onClick={reset}>Try again</button><Link className="primary" href="/">Home</Link></div></div></main><Footer/></>}
