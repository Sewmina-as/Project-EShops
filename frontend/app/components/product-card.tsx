"use client";

import Image from "next/image";
import Link from "next/link";
import { useState } from "react";
import { useRouter } from "next/navigation";
import { ArrowUpRight, Heart, Plus, Star } from "lucide-react";
import type { Product } from "../types";
import { money, shop, message } from "../lib/commerce";
import { productPhoto } from "../lib/merchandising";
import { useCart } from "../context/cart-context";
import { useAuth } from "../context/auth-context";

export function ProductActions({ product }: { product: Product }) {
  const { addToCart, ready } = useCart();
  const { user } = useAuth();
  const router = useRouter();
  const [adding, setAdding] = useState(false);
  const [saving, setSaving] = useState(false);
  const [note, setNote] = useState("");
  async function save() {
    if (!user) {router.push("/login"); return;}
    setSaving(true);
    try {await shop("/wishlist/"+product.id, "PUT"); setNote("Saved to wishlist.");}
    catch (error) {setNote(message(error));}
    finally {setSaving(false);}
  }
  return <div className="purchase"><div className="actions"><button disabled={!ready || adding || product.inStock === false}
    onClick={async()=>{setAdding(true);try{await addToCart(product);}finally{setAdding(false);}}}><Plus size={16}/>{product.inStock === false ? "Sold out" : adding ? "Adding…" : "Add to bag"}</button>
    <button className="secondary" aria-label={"Save "+product.name+" to wishlist"} disabled={saving} onClick={save}><Heart size={17}/></button></div>
    {note && <small role="status">{note}</small>}</div>;
}
export default function ProductCard({ product:p }: { product:Product }) {
  const sale = !!p.originalPrice && p.originalPrice>p.price;
  return <article className="tile"><Link href={"/product/"+p.id} className="tile-link"><div className="tile-photo">
    <Image src={productPhoto(p.imageUrl)} alt={p.name} width={400} height={400} unoptimized/>
    {sale && <span className="sale">−{Math.round(100*(1-p.price/p.originalPrice!))}%</span>}
    <span className="tile-quick" aria-hidden="true">View details <ArrowUpRight size={13}/></span></div>
    <div className="tile-meta"><small>{p.soldBy || p.category}</small>{Number(p.reviewCount)>0 && <span className="rating"><Star size={12}/>{p.rating}</span>}</div>
    <h3>{p.name}</h3></Link><p className="tile-price">{money(p.price)} {sale && <del>{money(p.originalPrice!)}</del>}</p><ProductActions product={p}/></article>;
}
