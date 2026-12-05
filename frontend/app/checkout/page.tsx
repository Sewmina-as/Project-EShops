"use client";
import {useRouter} from "next/navigation";
import {useEffect,useState} from "react";
import Link from "next/link";
import {Frame,useAction} from "../components/workspace";
import {useAuth} from "../context/auth-context";
import {useCart} from "../context/cart-context";
import {ApiError} from "../lib/api";
import {money,shop,type Order} from "../lib/commerce";
interface Attempt {key:string;payload:{shippingAddress:Record<string,string>;paymentMethod:string}}
const addressCompletion:Record<string,string>={fullName:"name",phone:"tel",line1:"address-line1",city:"address-level2",district:"address-level1",postalCode:"postal-code"};
function Checkout(){
 const {user}=useAuth();const {cart,reload,ready,error:cartError}=useCart();const router=useRouter();const {act,error,busy}=useAction();
 const storage="kadevia.checkout."+user?.id; const [saved,setSaved]=useState<Attempt|null>(null);
 useEffect(()=>{const raw=sessionStorage.getItem(storage);if(raw){try{const attempt=JSON.parse(raw);if(attempt.key&&attempt.payload)Promise.resolve().then(()=>setSaved(attempt));}catch{sessionStorage.removeItem(storage);}}},[storage]);
 async function submit(attempt:Attempt){
   sessionStorage.setItem(storage,JSON.stringify(attempt));setSaved(attempt);
   try {const order=await shop<Order>("/orders","POST",attempt.payload,attempt.key);
     sessionStorage.removeItem(storage);setSaved(null);await reload();router.replace("/orders/"+order.id);
   } catch(e){if(e instanceof ApiError&&[400,404,409,422].includes(e.status)&&!e.message.toLowerCase().includes("still being processed")){
     sessionStorage.removeItem(storage);setSaved(null);await reload();
   }throw e;}
 }
 if(saved)return <div className="panel"><p>A checkout request is awaiting confirmation. Retry with the same order details to recover the result.</p><button disabled={busy} onClick={()=>act(()=>submit(saved))}>Check order</button>{error&&<p role="alert">{error}</p>}</div>;
 if(cartError)return <div className="account-state" role="alert"><p>{cartError}</p><button onClick={reload}>Reload bag</button></div>;
 if(!ready)return <p role="status">Loading your bag…</p>;
 if(!cart?.items.length || cart.hasIssues)return <div className="account-state"><p>{cart?.hasIssues ? "Review the flagged items before checkout." : "Your bag is empty."}</p><Link className="primary" href="/cart">Review your bag</Link></div>;
 return <form className="panel fields checkout-fields" onSubmit={e=>{e.preventDefault();const f=new FormData(e.currentTarget);const shippingAddress:Record<string,string>={country:"LK"};
 for(const field of ["fullName","phone","line1","city","district","postalCode"])shippingAddress[field]=String(f.get(field)||"").trim();
 void act(()=>submit({key:crypto.randomUUID(),payload:{shippingAddress,paymentMethod:String(f.get("paymentMethod"))}}));}}>
 <h2>Delivery details</h2>
 {Object.entries({fullName:"Recipient",phone:"Phone",line1:"Street address",city:"City",district:"District (optional)",postalCode:"Postal code (optional)"}).map(([id,label])=><label key={id}>{label}<input name={id} type={id==="phone"?"tel":"text"} autoComplete={addressCompletion[id]} defaultValue={id==="fullName"?user?.fullName:""} required={["fullName","phone","line1","city"].includes(id)}/></label>)}
 <h2>Payment</h2><label>Payment method<select name="paymentMethod"><option value="CASH_ON_DELIVERY">Cash on delivery</option><option value="ONLINE">Pay online</option></select></label>
 <p>{cart.itemCount} items · Delivery {money(cart.shippingFee)} · <strong>Total {money(cart.total)}</strong></p>{error&&<p role="alert">{error}</p>}<button disabled={busy}>{busy?"Placing order…":"Place order"}</button></form>
}
export default function Page(){return <Frame title="Checkout"><Checkout/></Frame>}
