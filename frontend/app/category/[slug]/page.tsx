import Catalog, { type CatalogQuery } from "../../components/catalog";

export default async function Page({ params, searchParams }: {
  params: Promise<{ slug: string }>; searchParams: Promise<CatalogQuery>;
}) {
  return <Catalog category={(await params).slug} query={await searchParams}/>;
}
