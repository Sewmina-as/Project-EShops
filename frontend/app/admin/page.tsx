"use client";
import {useState} from "react";
import {Frame,useResource,Feedback,useAction,Pager} from "../components/workspace";
import {money,shop,type Store,type Order} from "../lib/commerce";
import type {PageResponse} from "../types";
interface Payment {id:string;orderId:string;amount:number;status:string;note:string}
function Dashboard(){const [page,set]=useState(0);const [section,tab]=useState("stores");const path="/admin/"+section+"?page="+page;
 const stores=useResource<PageResponse<Store>>(section==="stores"?path:null);const orders=useResource<PageResponse<Order>>(section==="orders"?path:null);const payments=useResource<PageResponse<Payment>>(section==="payments"?path:null);const {act,busy,error}=useAction();
 const [orderId,select]=useState("");const order=useResource<Order>(section==="orders"&&orderId?"/admin/orders/"+orderId:null);
 const r=section==="stores"?stores:section==="orders"?orders:payments;
 return <><nav className="chips">{["stores","orders","payments"].map(t=><button aria-pressed={t===section} key={t} onClick={()=>{tab(t);set(0);select("");}}>{t}</button>)}</nav>{!r.data?<Feedback error={r.error} retry={r.reload}/>:!r.data.items.length&&<p>No entries.</p>}
 {section==="stores"&&stores.data?.items.map(s=><div className="row" key={s.id}><div><b>{s.name}</b><p>{s.description} · {s.status}</p></div><div className="actions">{(s.status==="PENDING"?["ACTIVE","REJECTED"]:s.status==="ACTIVE"?["SUSPENDED"]:["ACTIVE"]).map(status=><button key={status} disabled={busy} onClick={()=>{if(window.confirm("Change "+s.name+" to "+status+"?"))void act(async()=>{await shop("/admin/stores/"+s.id+"/status","PUT",{status});r.reload();});}}>{status}</button>)}</div></div>)}
 {section==="orders"&&orders.data?.items.map(o=><button className="row" key={o.id} onClick={()=>select(o.id)}>{o.orderNumber} · {o.status} · {money(o.total)}</button>)}
 {section==="orders"&&order.data&&order.data.shipments.map(s=><div className="panel" key={s.id}><h3>{s.soldBy}</h3><p>{s.items.map(i=>i.name+" × "+i.quantity).join(", ")} · {s.status}</p>{["CONFIRMED","PROCESSING","SHIPPED"].includes(s.status)&&<button disabled={busy} onClick={()=>act(async()=>{await shop("/admin/orders/"+orderId+"/shipments/"+s.id+"/status","PUT",{status:({CONFIRMED:"PROCESSING",PROCESSING:"SHIPPED",SHIPPED:"DELIVERED"})[s.status]});order.reload();r.reload();})}>Advance shipment</button>}</div>)}
 {section==="payments"&&payments.data?.items.map(p=><div className="row" key={p.id}><span>Order {p.orderId}<br/>{p.note}</span><b>{p.status} · {money(p.amount)}</b></div>)}<Pager page={page} set={set} next={r.data?.hasNext}/><p role="alert">{error||order.error}</p></>}
export default function Page(){return <Frame title="Administration" role="ADMIN"><Dashboard/></Frame>}
