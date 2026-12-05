"use client";

import Link from "next/link";
import Image from "next/image";
import { Heart, Search, ShoppingBag, UserRound, Package } from "lucide-react";
import { useAuth } from "../context/auth-context";
import { useCart } from "../context/cart-context";

export default function Header() {
  const { user } = useAuth();
  const { cartCount } = useCart();
  return <>
    <div className="utility">
      <span className="utility-left"><span className="utility-dot" aria-hidden="true"/> Sri Lanka · LKR · Islandwide Delivery</span>
      <Link href="/orders"><Package size={14}/> Track your orders</Link>
    </div>
    <header className="mast">
      <Link className="brand" href="/"><Image src="/kadevia.png" width={37} height={37} alt=""/>Kadevia</Link>
      <nav aria-label="Shop navigation"><Link href="/search">Shop all</Link><Link href="/#departments">Departments</Link>
        {user?.roles.includes("ADMIN") && <Link href="/admin">Admin</Link>}
        {user?.roles.includes("VENDOR") && <Link href="/seller">Seller</Link>}
      </nav>
      <form action="/search" role="search"><input name="q" aria-label="Search products" placeholder="Search the market" maxLength={100}/><button aria-label="Search"><Search size={18}/></button></form>
      <div className="user-tools"><Link href="/wishlist" aria-label="Wishlist"><Heart/></Link>
        <Link href={user ? "/settings" : "/login"} aria-label={user ? "Account settings" : "Sign in"}><UserRound/></Link>
        <Link href="/cart" aria-label={`Shopping bag, ${cartCount} items`}><ShoppingBag/><b>{cartCount}</b></Link></div>
    </header>
  </>;
}
