"use client";
import Link from "next/link";
import {useState} from "react";
import {Package} from "lucide-react";
import {Frame,useResource,Feedback,Pager} from "../components/workspace";
import {money,type Order} from "../lib/commerce";
import type {PageResponse} from "../types";
export default function Page(){const [page,set]=useState(0);const r=useResource<PageResponse<Order>>("/orders?page="+page);
return <Frame title="Your orders">{r.data?<>{r.data.items.map(o=><Link className="row" href={"/orders/"+o.id} key={o.id}><span className="order-id"><Package size={17}/><b>{o.orderNumber}</b></span><span className="order-meta"><span className={"status-pill status-"+o.status}>{o.status.replaceAll("_"," ")}</span><strong>{money(o.total)}</strong></span></Link>)}{!r.data.items.length&&<div className="empty-bag"><h2>No orders yet</h2><p>Once you place an order, you can track every shipment here.</p><Link className="primary" href="/search">Browse the market</Link></div>}<Pager page={page} set={set} next={r.data.hasNext}/></>:<Feedback error={r.error} retry={r.reload}/>}</Frame>}
