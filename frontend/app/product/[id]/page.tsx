import Image from "next/image";
import Link from "next/link";
import { notFound } from "next/navigation";
import { ChevronRight, RotateCcw, ShieldCheck, Star, Truck } from "lucide-react";
import Header from "../../components/header";
import Footer from "../../components/footer";
import Reviews from "../../components/reviews";
import ProductCard, { ProductActions } from "../../components/product-card";
import { getProductById, getProducts, ApiError } from "../../lib/api";
import { productPhoto } from "../../lib/merchandising";
import { money } from "../../lib/commerce";

export default async function Page({ params }: { params: Promise<{id:string}> }) {
  const { id } = await params;
  if (!/^\d+$/.test(id)) notFound();
  const p = await getProductById(id).catch(error => { if (error instanceof ApiError && error.status === 404) notFound(); throw error; });
  const related = p.categorySlug ? await getProducts({category:p.categorySlug,size:5}).then(page => page.items.filter(item => item.id !== p.id).slice(0,4)).catch(() => []) : [];
  const sale = !!p.originalPrice && p.originalPrice > p.price;
  return <><Header/><main className="market">
    <nav className="crumb" aria-label="Breadcrumb"><Link href="/">Home</Link><ChevronRight/><Link href="/search">Shop</Link>
      {p.categorySlug && <><ChevronRight/><Link href={"/category/"+p.categorySlug}>{p.category}</Link></>}</nav>
    <div className="product-spread">
      <div className="product-shot">
        <Image src={productPhoto(p.imageUrl)} alt={p.name} width={680} height={680} unoptimized/>
        {sale && <span className="sale">−{Math.round(100*(1-p.price/p.originalPrice!))}% OFF</span>}
      </div>
      <section className="buy-panel">
        <span className="buy-badge">{p.brand || p.category}</span>
        <h1>{p.name}</h1>
        {Number(p.reviewCount)>0 && <span className="rating"><Star size={15}/> {p.rating} / 5 · {p.reviewCount} reviews</span>}
        <p className="price">{money(p.price)} {sale ? <del>{money(p.originalPrice!)}</del> : null}</p>
        <p className="buy-desc">{p.description}</p>
        <dl>
          <div><dt>Sold by</dt><dd>{p.soldBy || "Kadevia"}</dd></div>
          <div><dt>Availability</dt><dd className={p.inStock===false ? "stock-out" : "stock-in"}>{p.inStock===false ? "Sold out" : "In stock & ready to ship"}</dd></div>
        </dl>
        <ProductActions product={p}/>
        <div className="buy-promises">
          <span><Truck size={15}/> Islandwide delivery</span>
          <span><ShieldCheck size={15}/> PayHere &amp; COD</span>
          <span><RotateCcw size={15}/> 7-day returns</span>
        </div>
      </section>
    </div>
    <div id="reviews" className="reviews-wrap"><Reviews id={id}/></div>
    {!!related.length && <section className="retail-section"><div className="section-top"><h2>More in {p.category}</h2><Link href={"/category/"+p.categorySlug}>View category</Link></div><div className="tiles">{related.map(item=><ProductCard key={item.id} product={item}/>)}</div></section>}
    </main><Footer/></>;
}
