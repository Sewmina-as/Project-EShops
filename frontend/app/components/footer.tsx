import Link from "next/link";
export default function Footer() {
  return <footer className="foot"><div><strong>Kadevia</strong><p>Sri Lankan marketplace · LKR</p></div>
    <nav aria-label="Shop"><b>Shop</b><Link href="/search">All products</Link><Link href="/#departments">Departments</Link><Link href="/wishlist">Saved items</Link></nav>
    <nav aria-label="Your account"><b>Your account</b><Link href="/orders">Track an order</Link><Link href="/settings">Settings</Link><Link href="/seller">Sell on Kadevia</Link></nav>
  </footer>;
}
