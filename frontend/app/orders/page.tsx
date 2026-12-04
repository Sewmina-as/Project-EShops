"use client";
import Link from "next/link";
import {useState} from "react";
import {Frame,useResource,Feedback,Pager} from "../components/workspace";
import {money,type Order} from "../lib/commerce";
import type {PageResponse} from "../types";
export default function Page(){const [page,set]=useState(0);const r=useResource<PageResponse<Order>>("/orders?page="+page);
return <Frame title="Your orders">{r.data?<>{r.data.items.map(o=><Link className="row" href={"/orders/"+o.id} key={o.id}><b>{o.orderNumber}</b><span>{o.status.replaceAll("_"," ")} · {money(o.total)}</span></Link>)}{!r.data.items.length&&<p>No orders yet. <Link href="/search">Browse the market</Link></p>}<Pager page={page} set={set} next={r.data.hasNext}/></>:<Feedback error={r.error} retry={r.reload}/>}</Frame>}
