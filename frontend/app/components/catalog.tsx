import Header from "./header";
import Footer from "./footer";
import ProductCard from "./product-card";
import Link from "next/link";
import {getProducts,getCategories} from "../lib/api";
export default async function Catalog({q,category,page=0}:{q?:string;category?:string;page?:number}){
 const [products,categories]=await Promise.all([getProducts({q,category,page,size:16}),getCategories()]);
 function url(n:number){const params=new URLSearchParams({page:String(n)});if(q)params.set("q",q);return (category?"/category/"+category:"/search")+"?"+params;}
 return <><Header/><main className="market"><h1>{category?categories.find(c=>c.slug===category)?.name||"Category":q?"Results for “"+q+"”":"The market"}</h1><nav className="chips"><Link href="/search">All products</Link>{categories.map(c=><Link href={"/category/"+c.slug} key={c.id}>{c.name}</Link>)}</nav><p>{products.totalItems} products</p><section className="tiles">{products.items.map(p=><ProductCard key={p.id} product={p}/>)}</section>{!products.items.length&&<p>No products match this selection.</p>}<nav className="chips">{page>0&&<Link href={url(page-1)}>Previous</Link>}{products.hasNext&&<Link href={url(page+1)}>Next</Link>}</nav></main><Footer/></>
}
