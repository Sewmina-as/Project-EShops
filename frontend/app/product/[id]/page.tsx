import Image from "next/image";
import Link from "next/link";
import { notFound } from "next/navigation";
import { ChevronRight, Star } from "lucide-react";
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
  return <><Header/><main className="market">
    <nav className="crumb" aria-label="Breadcrumb"><Link href="/">Home</Link><ChevronRight/><Link href="/search">Shop</Link>
      {p.categorySlug && <><ChevronRight/><Link href={"/category/"+p.categorySlug}>{p.category}</Link></>}</nav>
    <div className="product-spread"><div className="product-shot"><Image src={productPhoto(p.imageUrl)} alt={p.name} width={680} height={680} unoptimized/></div>
      <section className="buy-panel"><small>{p.brand || p.category}</small><h1>{p.name}</h1>
        {Number(p.reviewCount)>0 && <span className="rating"><Star size={16}/> {p.rating} / 5 · Catalog rating</span>}
        <p className="price">{money(p.price)} {p.originalPrice && p.originalPrice>p.price ? <del>{money(p.originalPrice)}</del> : null}</p>
        <p>{p.description}</p><dl><div><dt>Sold by</dt><dd>{p.soldBy || "Kadevia"}</dd></div><div><dt>Availability</dt><dd>{p.inStock===false ? "Sold out" : "In stock"}</dd></div></dl>
        <ProductActions product={p}/></section></div>
    <div id="reviews"><Reviews id={id}/></div>
    {!!related.length && <section className="retail-section"><h2>More in {p.category}</h2><div className="tiles">{related.map(item=><ProductCard key={item.id} product={item}/>)}</div></section>}
    </main><Footer/></>;
}
