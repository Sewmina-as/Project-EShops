import Link from "next/link";
import Header from "./header";
import Footer from "./footer";
import ProductCard from "./product-card";
import { getCategories, getProducts } from "../lib/api";
import type { ProductSearchParams } from "../types";

const sorts = {
  NEWEST: "Newest first", PRICE_ASC: "Price: low to high", PRICE_DESC: "Price: high to low",
  RATING: "Highest rated", POPULAR: "Most popular", NAME_ASC: "Name: A to Z",
};
type Sort = NonNullable<ProductSearchParams["sort"]>;
export type CatalogQuery = Record<string, string | string[] | undefined>;

export default async function Catalog({ category, query }: { category?: string; query: CatalogQuery }) {
  const q = typeof query.q === "string" ? query.q.trim().slice(0, 100) : "";
  const sort: Sort = typeof query.sort === "string" && Object.hasOwn(sorts, query.sort) ? query.sort as Sort : "NEWEST";
  const inStock = query.inStock === "true";
  const page = typeof query.page === "string" && /^\d+$/.test(query.page) ? Math.min(Number(query.page), 10000) : 0;
  const [products, categories] = await Promise.all([
    getProducts({ category, q, sort, inStock, page, size: 16 }), getCategories(),
  ]);
  const path = category ? "/category/" + encodeURIComponent(category) : "/search";
  const filters = new URLSearchParams();
  if (q) filters.set("q", q);
  if (sort !== "NEWEST") filters.set("sort", sort);
  if (inStock) filters.set("inStock", "true");
  function pageUrl(number: number) {
    const params = new URLSearchParams(filters);
    params.set("page", String(number));
    return path + "?" + params;
  }
  return <><Header/><main className="market">
    <h1>{q ? `Results for “${q}”` : categories.find(c => c.slug === category)?.name || "The market"}</h1>
    <nav className="chips" aria-label="Shop by category"><Link href="/search">All products</Link>
      {categories.map(c => <Link key={c.id} href={"/category/" + c.slug} aria-current={category === c.slug ? "page" : undefined}>{c.name}</Link>)}</nav>
    <form action={path} className="catalog-tools">
      {q && <input type="hidden" name="q" value={q}/>}
      <label>Sort by <select name="sort" defaultValue={sort}>{Object.entries(sorts).map(([value, label]) =>
        <option key={value} value={value}>{label}</option>)}</select></label>
      <label><input type="checkbox" name="inStock" value="true" defaultChecked={inStock}/> In stock only</label>
      <button>Apply filters</button>
    </form>
    <p>{products.totalItems} products</p>
    <section className="tiles">{products.items.map(product => <ProductCard key={product.id} product={product}/>)}</section>
    {!products.items.length && <p>No products on this page. <Link href="/search">View all products</Link></p>}
    <nav className="chips" aria-label="Catalog pages">{page > 0 && <Link href={pageUrl(page - 1)}>Previous</Link>}
      {products.hasNext && <Link href={pageUrl(page + 1)}>Next</Link>}</nav>
  </main><Footer/></>;
}
