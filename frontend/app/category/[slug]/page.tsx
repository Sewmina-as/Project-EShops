import React from "react";
import Link from "next/link";
import { ArrowLeft, Tag } from "lucide-react";
import Header from "../../components/header";
import NavigationBar from "../../components/navigation-bar";
import Footer from "../../components/footer";
import ProductCard from "../../components/product-card";
import { getCategoryBySlug, getProducts } from "../../lib/api";
import { BackendCategory, Product } from "../../types";
import { CATEGORIES, FEATURED_PRODUCTS } from "../../data/mock-data";

interface CategoryPageProps {
  params: Promise<{ slug: string }>;
}

export default async function CategoryPage({ params }: CategoryPageProps) {
  const { slug } = await params;

  let category: BackendCategory | null = null;
  let products: Product[] = [];

  try {
    const [catData, prodPage] = await Promise.all([
      getCategoryBySlug(slug),
      getProducts({ category: slug, size: 24 }),
    ]);
    category = catData;
    products = prodPage.items;
  } catch {
    // Fallback to mock data matching category slug
    const mockCat = CATEGORIES.find((c) => c.href.endsWith(`/${slug}`));
    if (mockCat) {
      category = {
        id: 0,
        imageUrl: null,
        slug,
        name: mockCat.name,
        displayOrder: 1,
        active: true,
        productCount: 5,
      };
    }
    products = FEATURED_PRODUCTS.filter((p) => p.category.toLowerCase().includes(slug.toLowerCase()));
    if (products.length === 0) {
      products = FEATURED_PRODUCTS;
    }
  }

  const categoryName = category ? category.name : slug.replace(/-/g, " ").toUpperCase();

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
          <span className="text-slate-800 font-medium">{categoryName}</span>
        </div>

        {/* Category Header */}
        <div className="mb-8 rounded-2xl bg-gradient-to-r from-blue-50 via-indigo-50 to-purple-50 border border-blue-100/60 p-6 sm:p-8 flex items-center justify-between">
          <div>
            <div className="flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-blue-600 mb-1">
              <Tag className="h-3.5 w-3.5" />
              <span>Category</span>
            </div>
            <h1 className="text-2xl sm:text-3xl font-extrabold text-slate-900 tracking-tight">
              {categoryName}
            </h1>
            <p className="mt-1 text-sm text-slate-600">
              Showing {products.length} products
            </p>
          </div>
        </div>

        {/* Product Grid */}
        {products.length > 0 ? (
          <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 gap-4">
            {products.map((p) => (
              <ProductCard key={p.id} product={p} />
            ))}
          </div>
        ) : (
          <div className="text-center py-16 bg-white rounded-2xl border border-slate-200">
            <p className="text-base font-medium text-slate-600">
              No products found in this category right now.
            </p>
            <Link
              href="/"
              className="mt-4 inline-flex items-center gap-2 text-sm font-semibold text-blue-600 hover:text-blue-700"
            >
              <ArrowLeft className="h-4 w-4" /> Browse all products
            </Link>
          </div>
        )}
      </main>

      <Footer />
    </div>
  );
}
