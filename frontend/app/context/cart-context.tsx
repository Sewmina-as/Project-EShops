"use client";
import { createContext, useContext, useState, useEffect, useCallback, useRef } from "react";
import { useAuth } from "./auth-context";
import type { Product } from "../types";
import { shop, message, type Cart, type Line } from "../lib/commerce";

const guestKey = "kadevia.guest.cart";
function guest(): Line[] {
  try { const data = JSON.parse(localStorage.getItem(guestKey) || "[]");
    return Array.isArray(data) ? data.filter(line => Number.isSafeInteger(line?.productId) && line.quantity > 0 && line.quantity <= 100).slice(0,50) : [];
  } catch { return []; }
}
interface Basket { cartCount:number; lines:Line[]; cart:Cart|null; ready:boolean; error:string;
  addToCart:(product:Product)=>Promise<void>; quantity:(id:number, n:number)=>Promise<void>; reload:()=>Promise<void>;
  toastMessage:string|null; clearToast:()=>void }
const Context=createContext<Basket|null>(null);
export function CartProvider({children}:{children:React.ReactNode}) {
  const {user,isLoading}=useAuth();
  const [state,setState]=useState<{owner:string;lines:Line[];cart:Cart|null}|null>(null);
  const [error,setError]=useState("");
  const [toastMessage,setToast]=useState<string|null>(null);
  const owner=user?.id || "guest";
  const queue=useRef(Promise.resolve());
  const run=useCallback((task:()=>Promise<void>)=>{
    const result=queue.current.then(task);
    queue.current=result.catch(()=>{});
    return result;
  },[]);
  const reload=useCallback(()=>run(async()=>{
    try {
      const saved=guest();
      if(owner==="guest") setState({owner,lines:saved,cart:null});
      else {
        const cart=saved.length ? await shop<Cart>("/cart/merge","POST",{items:saved.map(({productId,quantity})=>({productId,quantity})),keepHighestQuantity:true}) : await shop<Cart>("/cart");
        if(saved.length) localStorage.removeItem(guestKey);
        setState({owner,lines:cart.items,cart});
      }
      setError("");
    } catch(e) {setError(message(e));}
  }),[owner,run]);
  useEffect(()=>{if(!isLoading) void reload();},[reload,isLoading]);
  useEffect(()=>{if(toastMessage){const timer=setTimeout(()=>setToast(null),3500);return ()=>clearTimeout(timer);}},[toastMessage]);
  const current=state?.owner===owner?state:null;
  function change(id:number,n:number,product?:Product) {
    return run(async()=>{
      if(isLoading || !current) throw Error("Cart is loading. Please retry.");
      if(owner==="guest"){
        const items=guest();
        const existing=items.find(row=>row.productId===id);
        const quantity=product?(existing?.quantity || 0)+1:n;
        if(quantity>100 || (!existing && items.length>=50)) throw Error("Cart limit reached.");
        const line=existing || {productId:id,name:product?.name || "",unitPrice:product?.price || 0,quantity:0};
        const next=items.filter(row=>row.productId!==id);
        if(quantity>0) next.push({...line,quantity});
        localStorage.setItem(guestKey,JSON.stringify(next));
        setState({owner,lines:next,cart:null});
      } else {
        const cart=product ? await shop<Cart>("/cart/items","POST",{productId:id,quantity:1})
          : await shop<Cart>("/cart/items/"+id,n?"PUT":"DELETE",n?{quantity:n}:undefined);
        setState({owner,lines:cart.items,cart});
      }
      setError(""); if(product) setToast(product.name+" added to cart");
    }).catch(e=>{setError(message(e));setToast(message(e));});
  }
  const lines=current?.lines || [];
  return <Context.Provider value={{lines,cart:current?.cart||null,ready:!!current&&!isLoading,error,
    cartCount:lines.reduce((sum,l)=>sum+l.quantity,0),addToCart:p=>change(Number(p.id),1,p),quantity:(id,n)=>change(id,n),
    reload,toastMessage,clearToast:()=>setToast(null)}}>{children}</Context.Provider>;
}
export function useCart(){const ctx=useContext(Context);if(!ctx) throw Error("Cart provider missing");return ctx;}
