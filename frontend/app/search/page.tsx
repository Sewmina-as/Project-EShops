import Catalog from "../components/catalog";
export default async function Page({searchParams}:{searchParams:Promise<{q?:string;page?:string}>}){const {q,page}=await searchParams;return <Catalog q={q} page={Math.max(0,Number.parseInt(page||"0")||0)}/>}
