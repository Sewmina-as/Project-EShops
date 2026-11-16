import React from "react";
import Link from "next/link";
import { ArrowLeft, Search as SearchIcon } from "lucide-react";
import Header from "../components/header";
import NavigationBar from "../components/navigation-bar";
import Footer from "../components/footer";
import ProductCard from "../components/product-card";
import { getProducts } from "../lib/api";
import { Product } from "../types";
import { FEATURED_PRODUCTS } from "../data/mock-data";

interface SearchPageProps {
  searchParams: Promise<{ q?: string }>;
}

export default async function SearchPage({ searchParams }: SearchPageProps) {
  const { q = "" } = await searchParams;

  let products: Product[] = [];
  let totalItems = 0;

  if (q.trim()) {
    try {
      const pageData = await getProducts({ q: q.trim(), size: 24 });
      products = pageData.items;
      totalItems = pageData.totalItems;
    } catch {
      // Fallback: search in mock data
      const queryLower = q.toLowerCase();
      products = FEATURED_PRODUCTS.filter(
        (p) =>
          p.name.toLowerCase().includes(queryLower) ||
          p.category.toLowerCase().includes(queryLower)
      );
      totalItems = products.length;
    }
  }

  return (
    <div className="min-h-screen flex flex-col bg-[#f8fafc]">
      <Header />
      <NavigationBar />

      <main className="flex-1 mx-auto max-w-7xl px-4 sm:px-6 lg:px-8 py-8 w-full">
        {/* Breadcrumb */}
        <div className="mb-6 flex items-center gap-2 text-sm text-slate-500">
          <Link href="/" className="hover:text-blue-600 flex items-center gap-1">
            <ArrowLeft className="h-4 w-4" /> Home
          </Link>
          <span>/</span>
          <span className="text-slate-800 font-medium">Search</span>
        </div>

        {/* Search Results Header */}
        <div className="mb-8 rounded-2xl bg-white border border-slate-200/80 p-6 sm:p-8 flex items-center justify-between shadow-2xs">
          <div>
            <div className="flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-slate-500 mb-1">
              <SearchIcon className="h-3.5 w-3.5" />
              <span>Search Results</span>
            </div>
            <h1 className="text-2xl sm:text-3xl font-extrabold text-slate-900 tracking-tight">
              {q ? `Results for "${q}"` : "All Products"}
            </h1>
            <p className="mt-1 text-sm text-slate-600">
              Found {totalItems} {totalItems === 1 ? "product" : "products"} matching your query
            </p>
          </div>
        </div>

        {/* Products Grid */}
        {products.length > 0 ? (
          <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 gap-4">
            {products.map((p) => (
              <ProductCard key={p.id} product={p} />
            ))}
          </div>
        ) : (
          <div className="text-center py-16 bg-white rounded-2xl border border-slate-200">
            <SearchIcon className="mx-auto h-12 w-12 text-slate-300 mb-3" />
            <h3 className="text-lg font-bold text-slate-800">No matching products found</h3>
            <p className="mt-1 text-sm text-slate-500">
              Try checking your spelling or using more general search terms.
            </p>
            <Link
              href="/"
              className="mt-5 inline-flex items-center gap-2 rounded-lg bg-blue-600 px-4 py-2.5 text-sm font-semibold text-white shadow-xs hover:bg-blue-700 transition-colors"
            >
              Browse Catalog
            </Link>
          </div>
        )}
      </main>

      <Footer />
    </div>
  );
}
