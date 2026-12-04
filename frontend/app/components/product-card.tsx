"use client";
import Link from "next/link";
import Image from "next/image";
import {useState} from "react";
import type {Product} from "../types";
import {money,shop,message} from "../lib/commerce";
import {useCart} from "../context/cart-context";
import {useAuth} from "../context/auth-context";
import {useRouter} from "next/navigation";
export function ProductActions({product}:{product:Product}){
 const {addToCart,ready}=useCart();const {user}=useAuth();const router=useRouter();
 const [note,setNote]=useState("");const [busy,setBusy]=useState(false);
 async function save(){if(!user){router.push("/login");return;}try{await shop("/wishlist/"+product.id,"PUT");setNote("Saved to wishlist.");}catch(e){setNote(message(e));}}
 return <div><div className="actions"><button disabled={!ready||busy||product.inStock===false} onClick={async()=>{setBusy(true);try{await addToCart(product);}finally{setBusy(false);}}}>{product.inStock===false?"Sold out":"Add to cart"}</button><button className="secondary" onClick={save}>Save</button></div>{note&&<small role="status">{note}</small>}</div>
}
export default function ProductCard({product:p}:{product:Product}){return <article className="tile"><Link href={"/product/"+p.id}><Image src={p.imageUrl} alt={p.name} width={320} height={220} unoptimized/><small>{p.soldBy||"Kadevia"}</small><h3>{p.name}</h3></Link><strong>{money(p.price)}</strong><ProductActions product={p}/></article>}
