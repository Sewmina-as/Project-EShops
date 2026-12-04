"use client";
import Link from "next/link";
import Image from "next/image";
import { ShoppingBag } from "lucide-react";
import { useAuth } from "../context/auth-context";
import { useCart } from "../context/cart-context";
export default function Header(){
 const {user}=useAuth(); const {cartCount}=useCart();
 return <header className="mast"><Link className="brand" href="/"><Image src="/kadevia.png" width={42} height={42} alt=""/>Kadevia</Link>
 <form action="/search"><input name="q" aria-label="Search products" placeholder="Search the market"/><button>Search</button></form>
 <nav><Link href="/orders">Orders</Link><Link href="/wishlist">Saved</Link>{user?.roles.includes("ADMIN")&&<Link href="/admin">Admin</Link>}
 {user?.roles.includes("VENDOR")&&<Link href="/seller">Seller</Link>}<Link href={user?"/settings":"/login"}>{user?.fullName||"Sign in"}</Link><Link href="/cart" aria-label={"Cart, "+cartCount+" items"}><ShoppingBag size={18}/> {cartCount}</Link></nav></header>
}
