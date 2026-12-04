import Header from "./components/header";
import Footer from "./components/footer";
import ProductCard from "./components/product-card";
import Newsletter from "./components/newsletter-section";
import Link from "next/link";
import {getFeaturedProducts,getBestSellingProducts,getCategories} from "./lib/api";
export const dynamic="force-dynamic";
export default async function Home(){const [featured,best,categories]=await Promise.all([getFeaturedProducts(8),getBestSellingProducts(4),getCategories()]);
return <><Header/><main className="market"><section className="cover"><div><h1>Discover the market.</h1><p>Browse independent sellers, compare prices in Sri Lankan rupees, and track each delivery.</p><Link className="primary" href="/search">Shop the catalog →</Link></div></section><nav className="chips">{categories.map(c=><Link key={c.id} href={"/category/"+c.slug}>{c.name}</Link>)}</nav>
{[{label:"Featured products",items:featured},{label:"Best sellers",items:best}].map(({label,items})=><section key={label}><h2>{label}</h2><div className="tiles">{items.map(p=><ProductCard key={p.id} product={p}/>)}</div></section>)}<Newsletter/></main><Footer/></>}
