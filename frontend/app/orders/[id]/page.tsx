"use client";
import {useParams} from "next/navigation";
import {useState} from "react";
import {Frame,Feedback,useAction,useResource} from "../../components/workspace";
import {shop,money,type Order} from "../../lib/commerce";
interface Checkout {checkoutUrl:string; fields:Record<string,string>}
export default function Page(){const {id}=useParams<{id:string}>();const r=useResource<Order>("/orders/"+id);const {act,error,busy}=useAction();const [simulate,setSimulate]=useState(false);
 async function pay(){const checkout=await shop<Checkout>("/payments/orders/"+id+"/checkout","POST");
 if(checkout.fields.merchant_id==="1200000"){setSimulate(true);return;}
 if(!["https://sandbox.payhere.lk/pay/checkout","https://www.payhere.lk/pay/checkout"].includes(checkout.checkoutUrl))throw Error("Invalid payment destination.");
 const form=document.createElement("form");form.method="POST";form.action=checkout.checkoutUrl;
 for(const [name,value] of Object.entries(checkout.fields)){const input=document.createElement("input");input.type="hidden";input.name=name;input.value=value;form.append(input);}
 sessionStorage.setItem("kadevia.lastPayment",id);document.body.append(form);form.submit();}
 const o=r.data;return <Frame title={o?.orderNumber||"Order details"}>{!o?<Feedback error={r.error} retry={r.reload}/>:<>
 <div className="panel"><div className="order-summary-head"><span className={"status-pill status-"+o.status}>{o.status.replaceAll("_"," ")}</span><strong>{money(o.total)}</strong></div><p>{o.paymentMethod.replaceAll("_"," ")}</p><div className="actions">
 {o.status==="PENDING_PAYMENT"&&(!simulate?<button disabled={busy} onClick={()=>act(pay)}>Continue to payment</button>:<button disabled={busy} onClick={()=>act(async()=>{await shop("/dev/payments/orders/"+id+"/simulate?result=SUCCESS","POST");r.reload();})}>Simulate successful payment (demo)</button>)}
 {["CONFIRMED","PENDING_PAYMENT"].includes(o.status)&&<button className="secondary" disabled={busy} onClick={()=>{if(window.confirm("Cancel this order?"))void act(async()=>{await shop("/orders/"+id+"/cancel","POST");r.reload();});}}>Cancel order</button>}<button className="secondary" onClick={r.reload}>Refresh status</button></div>{error&&<p role="alert">{error}</p>}</div>
 <h2>Shipments</h2>{o.shipments.map(s=><article className="panel" key={s.id}><div className="order-summary-head"><h3>{s.soldBy}</h3><span className={"status-pill status-"+s.status}>{s.status.replaceAll("_"," ")}</span></div>{s.trackingNumber&&<p>Tracking: <b>{s.trackingNumber}</b></p>}{s.items.map(l=><div className="row" key={l.productId}><span>{l.name} × {l.quantity}</span><strong>{money(l.unitPrice*l.quantity)}</strong></div>)}</article>)}</>}</Frame>}
