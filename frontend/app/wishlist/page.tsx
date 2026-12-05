"use client";
import Link from "next/link";
import {Heart, Trash2} from "lucide-react";
import {Frame,Feedback,useResource,useAction} from "../components/workspace";
import {shop,money} from "../lib/commerce";
import type {BackendProductResponse} from "../types";
export default function Page(){const r=useResource<{product:BackendProductResponse}[]>("/wishlist");const {busy,act,error}=useAction();return <Frame title="Saved products">{r.data? r.data.length?r.data.map(({product:p})=><div className="row" key={p.id}><Link className="order-id" href={"/product/"+p.id}><Heart size={16}/><span><b>{p.name}</b> · {money(p.price)}</span></Link><button className="secondary" disabled={busy} onClick={()=>act(async()=>{await shop("/wishlist/"+p.id,"DELETE");r.reload();})}><Trash2 size={14}/> Remove</button></div>):<div className="empty-bag"><h2>No saved items yet</h2><p>Tap the heart on any product to save it for later.</p><Link className="primary" href="/search">Explore catalog</Link></div>:<Feedback error={r.error} retry={r.reload}/>}{error&&<p role="alert">{error}</p>}</Frame>}
