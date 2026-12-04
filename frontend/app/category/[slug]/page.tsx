import Catalog from "../../components/catalog";
export default async function Page({params,searchParams}:{params:Promise<{slug:string}>;searchParams:Promise<{page?:string}>}){return <Catalog category={(await params).slug} page={Math.max(0,Number.parseInt((await searchParams).page||"0")||0)}/>}
