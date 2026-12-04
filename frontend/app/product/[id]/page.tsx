import Reviews from "../../components/reviews";
import {notFound} from "next/navigation";
import Image from "next/image";
import Link from "next/link";
import {getProductById,ApiError} from "../../lib/api";
import {money} from "../../lib/commerce";
import Header from "../../components/header";
import Footer from "../../components/footer";
import {ProductActions} from "../../components/product-card";
export default async function Page({params}:{params:Promise<{id:string}>}){const {id}=await params;if(!/^\d+$/.test(id))notFound();
 const p=await getProductById(id).catch(e=>{if(e instanceof ApiError&&e.status===404)notFound();throw e;});
 return <><Header/><main className="market"><Link href="/search">← Catalog</Link><div className="detail"><Image alt={p.name} src={p.imageUrl} width={640} height={500} unoptimized/><section><small>{p.category}</small><h1>{p.name}</h1><p>Sold by {p.soldBy}</p><h2>{money(p.price)}</h2><p>{p.description}</p><ProductActions product={p}/></section></div><Reviews id={id}/></main><Footer/></>}
