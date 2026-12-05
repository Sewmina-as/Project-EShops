import Link from "next/link";
import Image from "next/image";
import { ArrowRight, ArrowUpRight, Headphones, LayoutGrid, RotateCcw, ShieldCheck, Sparkles, Truck } from "lucide-react";
import Header from "./components/header";
import Footer from "./components/footer";
import Newsletter from "./components/newsletter-section";
import ProductCard from "./components/product-card";
import Reveal from "./components/reveal";
import { getFeaturedProducts, getBestSellingProducts, getCategories } from "./lib/api";
import { departmentPhotos } from "./lib/merchandising";
import type { Product } from "./types";

export const dynamic = "force-dynamic";

function Shelf({ title, subtitle, items }: { title: string; subtitle?: string; items: PromiseSettledResult<Product[]> }) {
  if (items.status === "fulfilled" && !items.value.length) return null;
  return (
    <Reveal>
      <section className="retail-section">
        <div className="section-top">
          <div>
            <h2>{title}</h2>
            {subtitle && <p className="section-sub">{subtitle}</p>}
          </div>
          <Link href="/search">Shop all <ArrowRight size={16} /></Link>
        </div>
        {items.status === "fulfilled" ? (
          <div className="tiles">
            {items.value.map((p, index) => (
              <div key={p.id} className="tile-stagger" style={{ animationDelay: `${index * 65}ms` }}>
                <ProductCard product={p} />
              </div>
            ))}
          </div>
        ) : (
          <p role="status">Products couldn’t load. <Link href="/search">Browse the catalog</Link></p>
        )}
      </section>
    </Reveal>
  );
}

export default async function Home() {
  const [featured, best, categories] = await Promise.allSettled([getFeaturedProducts(8), getBestSellingProducts(4), getCategories()]);
  return <>
    <Header />
    <main className="market retail">
      <section className="campaign">
        <Image fill priority sizes="100vw" src="/studio-campaign.webp" alt="Burgundy desk lamp, linen journals and pen in warm afternoon light" />
        <div className="campaign-copy">
          <span className="campaign-eyebrow"><Sparkles size={13} /> Curated Workspace Edit</span>
          <h1>Make room<br />for <em>good design.</em></h1>
          <p>Desk lighting, linen journals and tactile essentials for a calmer studio.</p>
          <div className="campaign-actions">
            <Link className="campaign-link" href="/search?q=desk">Shop the desk edit <ArrowUpRight size={18} /></Link>
            <Link className="campaign-ghost" href="/#departments">Explore departments</Link>
          </div>
        </div>
        <Link href="/category/home-living" className="campaign-float">
          <span className="campaign-float-thumb">
            <Image src="/desk-lamp.webp" width={68} height={68} alt="Artisan Desk Lamp" />
          </span>
          <div>
            <small>Featured Studio Piece</small>
            <strong>Warm Studio Lighting</strong>
            <span>Home &amp; Living <ArrowRight size={13} /></span>
          </div>
        </Link>
      </section>

      <Reveal>
        <section className="trust-strip" aria-label="Marketplace promises">
          <div className="trust-item"><span className="trust-icon trust-indigo"><Truck size={19} /></span><div><strong>Islandwide Delivery</strong><span>Free shipping over LKR 10,000</span></div></div>
          <div className="trust-item"><span className="trust-icon trust-teal"><Sparkles size={19} /></span><div><strong>Independent Sellers</strong><span>Curated Sri Lankan &amp; global brands</span></div></div>
          <div className="trust-item"><span className="trust-icon trust-amber"><ShieldCheck size={19} /></span><div><strong>Secure Payments</strong><span>PayHere &amp; Cash on Delivery</span></div></div>
          <div className="trust-item"><span className="trust-icon trust-rose"><RotateCcw size={19} /></span><div><strong>Easy Returns</strong><span>Hassle-free order tracking</span></div></div>
        </section>
      </Reveal>

      <Reveal>
        <section id="departments" className="retail-section">
          <div className="section-top">
            <div>
              <h2>Shop by department</h2>
              <p className="section-sub">Eight vibrant aisles from independent makers and everyday brands</p>
            </div>
            <Link href="/search">Browse all <ArrowRight size={16} /></Link>
          </div>
          {categories.status === "fulfilled" && categories.value.length ? (
            <div className="department-grid">
              {categories.value.map((c, idx) => (
                <Link key={c.id} href={"/category/" + c.slug} className={"dept-" + c.slug} style={{ animationDelay: `${idx * 45}ms` }}>
                  <span>{departmentPhotos[c.slug] ? <Image src={departmentPhotos[c.slug]} width={150} height={150} alt="" /> : <LayoutGrid />}</span>
                  <b>{c.name}</b>
                  <small>{c.productCount} products</small>
                </Link>
              ))}
            </div>
          ) : (
            <Link href="/search">Open the catalog</Link>
          )}
        </section>
      </Reveal>

      <Shelf title="Featured finds" subtitle="Handpicked releases and studio favorites" items={featured} />

      <Reveal>
        <aside className="audio-edit">
          <div className="audio-stage">
            <span className="audio-ring audio-ring-1" aria-hidden="true" />
            <span className="audio-ring audio-ring-2" aria-hidden="true" />
            <div className="audio-pedestal">
              <Image src="/demo-product-6.webp" width={340} height={340} alt="Over-ear headphones" />
            </div>
          </div>
          <div className="audio-copy">
            <span className="audio-eyebrow"><Headphones size={13} /> Sound &amp; Focus</span>
            <h2>Personal audio</h2>
            <p>Studio-grade over-ear headphones, crisp earbuds, and wireless speakers tuned for deep work.</p>
            <div className="audio-pills" aria-hidden="true">
              <span>Wireless Audio</span>
              <span>Deep Bass</span>
              <span>All-Day Comfort</span>
            </div>
            <Link href="/search?q=headphones">Shop headphones <ArrowRight size={16} /></Link>
          </div>
        </aside>
      </Reveal>

      <Reveal>
        <section className="editorial-duo" aria-label="Curated collections">
          <Link href="/category/books" className="editorial-card">
            <Image src="/desk-set.webp" fill sizes="(max-width: 700px) 100vw, 50vw" alt="Olive linen notebook and black fountain pen on oak desk" />
            <div className="editorial-overlay">
              <span>Paper &amp; Thought</span>
              <h3>Stationery &amp; Books</h3>
              <p>Linen-bound journals and enduring reads <ArrowUpRight size={15} /></p>
            </div>
          </Link>
          <Link href="/category/fashion" className="editorial-card">
            <Image src="/demo-product-9.webp" fill sizes="(max-width: 700px) 100vw, 50vw" alt="Structured cognac leather handbag" />
            <div className="editorial-overlay">
              <span>Everyday Craft</span>
              <h3>Leather &amp; Apparel</h3>
              <p>Timeless bags, outerwear and footwear <ArrowUpRight size={15} /></p>
            </div>
          </Link>
        </section>
      </Reveal>

      <Shelf title="Best sellers" subtitle="Most loved by shoppers across Sri Lanka" items={best} />

      <Reveal>
        <Newsletter />
      </Reveal>
    </main>
    <Footer />
  </>;
}
