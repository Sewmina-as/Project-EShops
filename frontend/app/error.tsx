"use client";
import Link from "next/link";
import Header from "./components/header";
export default function ErrorPage({reset}:{reset:()=>void}){return <><Header/><main className="market"><h1>Couldn’t load this page</h1><p>The shop service may be temporarily unavailable.</p><button onClick={reset}>Try again</button> <Link href="/">Home</Link></main></>}
