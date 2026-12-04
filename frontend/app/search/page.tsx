import Catalog, { type CatalogQuery } from "../components/catalog";

export default async function Page({ searchParams }: { searchParams: Promise<CatalogQuery> }) {
  return <Catalog query={await searchParams}/>;
}
