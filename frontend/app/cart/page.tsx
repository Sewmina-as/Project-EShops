"use client";
import Link from "next/link";
import { ShoppingBag, Trash2 } from "lucide-react";
import { useCart } from "../context/cart-context";
import { useAuth } from "../context/auth-context";
import { money } from "../lib/commerce";
import { Frame } from "../components/workspace";

export default function Page() {
  const {lines,cart,ready,quantity,error,reload} = useCart();
  const {user} = useAuth();
  return <Frame title="Shopping bag" privatePage={false}>
    {error && <p role="alert">{error} <button onClick={reload}>Refresh</button></p>}
    {!ready ? <p role="status" className="panel">Loading your bag…</p> : !lines.length ? <section className="empty-bag"><span className="empty-bag-icon"><ShoppingBag size={36}/></span><h2>Your bag is empty</h2><p>Discover curated products from independent Sri Lankan sellers.</p><Link className="primary" href="/search">Explore the market</Link></section> :
      <div className="basket-layout"><div>{lines.map(line=><article className="bag-line" key={line.productId}>
        <div className="bag-item-meta"><span className="bag-thumb" aria-hidden="true"><ShoppingBag size={20}/></span><div><Link href={"/product/"+line.productId}><b>{line.name}</b></Link><p>{money(line.unitPrice)} each</p>{line.issue && <p role="alert">{line.issue}</p>}</div></div>
        <div className="quantity"><button aria-label={"Decrease "+line.name} onClick={()=>quantity(line.productId,line.quantity-1)}>−</button><span>{line.quantity}</span>
          <button aria-label={"Increase "+line.name} onClick={()=>quantity(line.productId,line.quantity+1)}>+</button></div>
        <strong>{money(line.quantity*line.unitPrice)}</strong><button className="remove" onClick={()=>quantity(line.productId,0)}><Trash2 size={14}/> Remove</button>
      </article>)}</div><aside className="receipt"><h2>Order summary</h2><div><span>Subtotal</span> <strong>{money(lines.reduce((s,l)=>s+l.quantity*l.unitPrice,0))}</strong></div>
        {cart && <><div><span>Delivery</span> <strong>{money(cart.shippingFee)}</strong></div><div className="receipt-total"><span>Total</span> <strong>{money(cart.total)}</strong></div></>}
        {!cart?.hasIssues && <Link className="primary" href={user?"/checkout":"/login?next=cart"}>{user?"Continue to checkout":"Sign in to check out"}</Link>}</aside></div>}
    </Frame>;
}
