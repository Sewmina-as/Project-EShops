import Link from "next/link";
import Image from "next/image";
import { ArrowUpRight, MapPin, ShieldCheck, Sparkles } from "lucide-react";

export default function Footer() {
  return (
    <footer className="foot">
      <div className="foot-glow" aria-hidden="true" />
      <div className="foot-inner">
        <div className="foot-grid">
          <div className="foot-about">
            <Link href="/" className="foot-brand">
              <span className="foot-logo-wrap">
                <Image src="/kadevia.png" width={34} height={34} alt="" />
              </span>
              <strong>Kadevia</strong>
            </Link>
            <p className="foot-tagline">
              Sri Lanka&apos;s curated marketplace for independent studios, everyday tech, home goods, and craft — priced transparently in LKR.
            </p>
            <div className="foot-meta-pills">
              <span><MapPin size={13} /> Serving all 25 districts</span>
              <span><ShieldCheck size={13} /> Verified sellers</span>
            </div>
          </div>

          <nav aria-label="Shop">
            <b>Shop</b>
            <Link href="/search">All products</Link>
            <Link href="/#departments">Departments</Link>
            <Link href="/category/electronics">Electronics</Link>
            <Link href="/category/fashion">Fashion</Link>
            <Link href="/category/home-living">Home &amp; Living</Link>
            <Link href="/wishlist">Saved items</Link>
          </nav>

          <nav aria-label="Your account">
            <b>Your account</b>
            <Link href="/orders">Track an order</Link>
            <Link href="/cart">Shopping bag</Link>
            <Link href="/settings">Settings</Link>
            <Link href="/login">Sign in / Register</Link>
          </nav>

          <div className="foot-seller-card">
            <span className="foot-seller-tag"><Sparkles size={12} /> Merchant Studio</span>
            <h3>Sell on Kadevia</h3>
            <p>Launch your storefront, manage inventory, and ship islandwide from one workspace.</p>
            <Link href="/seller" className="foot-cta">
              Open seller hub <ArrowUpRight size={15} />
            </Link>
          </div>
        </div>

        <div className="foot-bottom">
          <p className="foot-copy">© 2026 Kadevia Marketplace · Colombo, Sri Lanka</p>
          <div className="foot-badges" aria-label="Accepted payment methods">
            <span>LKR Currency</span>
            <span>PayHere</span>
            <span>Visa &amp; Mastercard</span>
            <span>Cash on Delivery</span>
          </div>
        </div>
      </div>
    </footer>
  );
}
