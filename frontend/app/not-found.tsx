import Link from "next/link";
import Header from "./components/header";
import Footer from "./components/footer";

export default function NotFound() {
  return <><Header/><main className="market work"><div className="account-state">
    <span className="account-badge">404 · Not Found</span>
    <h1>Page unavailable</h1><p>This link may be out of date, or the item may have been removed.</p>
    <Link className="primary" href="/search">Browse the catalog</Link>
  </div></main><Footer/></>;
}
