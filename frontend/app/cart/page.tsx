"use client";
import Link from "next/link";
import {useCart} from "../context/cart-context";
import {money} from "../lib/commerce";
import {Frame} from "../components/workspace";
import {useAuth} from "../context/auth-context";
export default function Page(){const {lines,cart,ready,quantity,error,reload}=useCart();const {user}=useAuth();
 return <Frame title="Your cart" privatePage={false}>{error&&<p role="alert">{error} <button onClick={reload}>Refresh</button></p>}{!ready?<p>Loading cart…</p>:!lines.length?<p>Your cart is empty. <Link href="/search">Browse products</Link></p>:<>
 {lines.map(l=><article className="row" key={l.productId}><div><Link href={"/product/"+l.productId}><b>{l.name}</b></Link><p>{money(l.unitPrice)} each {l.issue&&" · "+l.issue}</p></div><div className="actions"><button aria-label={"Decrease "+l.name} onClick={()=>quantity(l.productId,l.quantity-1)}>−</button>{l.quantity}<button aria-label={"Increase "+l.name} onClick={()=>quantity(l.productId,l.quantity+1)}>+</button><button className="secondary" onClick={()=>quantity(l.productId,0)}>Remove</button></div></article>)}
 <div className="panel"><p>Subtotal <b>{money(lines.reduce((sum,l)=>sum+l.unitPrice*l.quantity,0))}</b></p>{cart&&<p>Delivery {money(cart.shippingFee)} · Total <b>{money(cart.total)}</b></p>}
 {!cart?.hasIssues&&<Link className="primary" href={user?"/checkout":"/login?next=cart"}>{user?"Continue to checkout":"Sign in to check out"}</Link>}</div></>}</Frame>}
