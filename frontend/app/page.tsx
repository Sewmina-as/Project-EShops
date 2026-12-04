import Link from "next/link";
import Image from "next/image";
import { ArrowRight, ArrowUpRight, LayoutGrid } from "lucide-react";
import Header from "./components/header";
import Footer from "./components/footer";
import Newsletter from "./components/newsletter-section";
import ProductCard from "./components/product-card";
import { getFeaturedProducts, getBestSellingProducts, getCategories } from "./lib/api";
import { departmentPhotos } from "./lib/merchandising";
import type { Product } from "./types";

export const dynamic = "force-dynamic";

function Shelf({ title, items }: { title: string; items: PromiseSettledResult<Product[]> }) {
  if (items.status === "fulfilled" && !items.value.length) return null;
  return <section className="retail-section"><div className="section-top"><h2>{title}</h2><Link href="/search">Shop all <ArrowRight size={16}/></Link></div>
    {items.status === "fulfilled" ? <div className="tiles">{items.value.map(p => <ProductCard key={p.id} product={p}/>)}</div> :
      <p role="status">Products couldn’t load. <Link href="/search">Browse the catalog</Link></p>}</section>;
}

export default async function Home() {
  const [featured, best, categories] = await Promise.allSettled([getFeaturedProducts(8), getBestSellingProducts(4), getCategories()]);
  return <><Header/><main className="market retail">
    <section className="campaign"><Image fill priority sizes="100vw" src="/studio-campaign.webp" alt="Burgundy desk lamp, linen journals and pen in warm afternoon light"/>
      <div className="campaign-copy"><h1>Make room<br/>for <em>good design.</em></h1>
        <p>Desk lighting, journals and accessories for your workspace.</p>
        <Link className="campaign-link" href="/search?q=desk">Shop the desk edit <ArrowUpRight size={18}/></Link></div>
    </section>
    <section id="departments" className="retail-section"><div className="section-top"><h2>Shop by department</h2><Link href="/search">Browse all <ArrowRight size={16}/></Link></div>
      {categories.status === "fulfilled" && categories.value.length ? <div className="department-grid">{categories.value.map(c =>
        <Link key={c.id} href={"/category/"+c.slug}><span>{departmentPhotos[c.slug] ? <Image src={departmentPhotos[c.slug]} width={150} height={150} alt=""/> : <LayoutGrid/>}</span>
          <b>{c.name}</b><small>{c.productCount} products</small></Link>)}</div> : <Link href="/search">Open the catalog</Link>}
    </section>
    <Shelf title="Featured finds" items={featured}/>
    <aside className="audio-edit"><Image src="/demo-product-6.webp" width={320} height={320} alt="Over-ear headphones"/><div><h2>Personal audio</h2><p>Explore headphones and wireless listening.</p><Link href="/search?q=headphones">Shop headphones <ArrowRight size={16}/></Link></div></aside>
    <Shelf title="Best sellers" items={best}/><Newsletter/>
  </main><Footer/></>;
}
