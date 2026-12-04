"use client";
import Link from "next/link";
import {Frame,Feedback,useResource,useAction} from "../components/workspace";
import {shop,money} from "../lib/commerce";
import type {BackendProductResponse} from "../types";
export default function Page(){const r=useResource<{product:BackendProductResponse}[]>("/wishlist");const {busy,act,error}=useAction();return <Frame title="Saved products">{r.data? r.data.length?r.data.map(({product:p})=><div className="row" key={p.id}><Link href={"/product/"+p.id}><b>{p.name}</b> · {money(p.price)}</Link><button disabled={busy} onClick={()=>act(async()=>{await shop("/wishlist/"+p.id,"DELETE");r.reload();})}>Remove</button></div>):<p>Your saved products will appear here. <Link href="/search">Explore catalog</Link></p>:<Feedback error={r.error} retry={r.reload}/>}<p role="status">{error}</p></Frame>}
