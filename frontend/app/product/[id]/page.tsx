import React from "react";
import Image from "next/image";
import Link from "next/link";
import { notFound } from "next/navigation";
import { Star, ShieldCheck, ArrowLeft, Truck, RotateCcw } from "lucide-react";
import Header from "../../components/header";
import NavigationBar from "../../components/navigation-bar";
import Footer from "../../components/footer";
import ProductCard from "../../components/product-card";
import { getProductById, getProducts } from "../../lib/api";
import { Product } from "../../types";
import { FEATURED_PRODUCTS } from "../../data/mock-data";

interface ProductPageProps {
  params: Promise<{ id: string }>;
}

export default async function ProductDetailPage({ params }: ProductPageProps) {
  const { id } = await params;

  let product: Product | null = null;
  let relatedProducts: Product[] = [];

  try {
    product = await getProductById(id);
    if (product.categorySlug) {
      const relatedPage = await getProducts({ category: product.categorySlug, size: 5 });
      relatedProducts = relatedPage.items.filter((p) => String(p.id) !== String(id));
    }
  } catch {
    // If backend doesn't have the product, try finding in mock data
    product = FEATURED_PRODUCTS.find((p) => String(p.id) === String(id)) || null;
  }

  if (!product) {
    notFound();
  }

  const currencyCode = product.currency || "LKR";
  const formattedPrice = new Intl.NumberFormat(currencyCode === "LKR" ? "en-LK" : "en-IN", {
    style: "currency",
    currency: currencyCode,
    maximumFractionDigits: 0,
  }).format(product.price);

  return (
    <div className="min-h-screen flex flex-col bg-[#f8fafc]">
      <Header />
      <NavigationBar />

      <main className="flex-1 mx-auto max-w-7xl px-4 sm:px-6 lg:px-8 py-8 w-full">
        {/* Breadcrumb */}
        <div className="mb-6 flex items-center gap-2 text-sm text-slate-500">
          <Link href="/" className="hover:text-blue-600 flex items-center gap-1">
            <ArrowLeft className="h-4 w-4" /> Back to Home
          </Link>
          <span>/</span>
          {product.categorySlug ? (
            <Link href={`/category/${product.categorySlug}`} className="hover:text-blue-600">
              {product.category}
            </Link>
          ) : (
            <span>{product.category}</span>
          )}
          <span>/</span>
          <span className="text-slate-800 font-medium truncate max-w-xs">{product.name}</span>
        </div>

        {/* Product Details Section */}
        <div className="grid grid-cols-1 md:grid-cols-2 gap-8 lg:gap-12 bg-white rounded-2xl border border-slate-200/80 p-6 sm:p-10 shadow-xs">
          {/* Product Image */}
          <div className="relative aspect-square w-full rounded-xl bg-slate-50 flex items-center justify-center p-6 border border-slate-100 overflow-hidden">
            <Image
              src={product.imageUrl}
              alt={product.name}
              fill
              className="object-contain p-4"
              priority
              sizes="(max-width: 768px) 100vw, 50vw"
            />
          </div>

          {/* Product Info */}
          <div className="flex flex-col justify-between space-y-6">
            <div>
              {product.brand && (
                <span className="text-xs font-bold uppercase tracking-wider text-blue-600 bg-blue-50 px-2.5 py-1 rounded-full">
                  {product.brand}
                </span>
              )}

              <h1 className="mt-3 text-2xl sm:text-3xl font-extrabold text-slate-900 tracking-tight leading-tight">
                {product.name}
              </h1>

              {/* Rating */}
              <div className="mt-3 flex items-center gap-2">
                <div className="flex items-center gap-0.5">
                  {[1, 2, 3, 4, 5].map((starIndex) => (
                    <Star
                      key={starIndex}
                      className={`h-4 w-4 ${
                        starIndex <= Math.round(product!.rating)
                          ? "fill-amber-400 text-amber-400"
                          : "fill-slate-200 text-slate-200"
                      }`}
                    />
                  ))}
                </div>
                <span className="text-sm font-semibold text-slate-700">{product.rating}</span>
                <span className="text-sm text-slate-400">({product.reviewCount} customer reviews)</span>
              </div>

              {/* Price */}
              <div className="mt-6 flex items-baseline gap-3">
                <span className="text-3xl font-extrabold text-slate-900">{formattedPrice}</span>
                {product.originalPrice && (
                  <span className="text-lg text-slate-400 line-through">
                    {new Intl.NumberFormat(currencyCode === "LKR" ? "en-LK" : "en-IN", {
                      style: "currency",
                      currency: currencyCode,
                      maximumFractionDigits: 0,
                    }).format(product.originalPrice)}
                  </span>
                )}
                {product.discountPercent ? (
                  <span className="text-xs font-bold text-emerald-700 bg-emerald-50 border border-emerald-200 px-2.5 py-0.5 rounded-full">
                    {product.discountPercent}% OFF
                  </span>
                ) : null}
              </div>

              {/* Stock Status */}
              <div className="mt-4 flex items-center gap-2">
                <span
                  className={`h-2.5 w-2.5 rounded-full ${
                    product.inStock !== false ? "bg-emerald-500" : "bg-rose-500"
                  }`}
                />
                <span
                  className={`text-sm font-medium ${
                    product.inStock !== false ? "text-emerald-700" : "text-rose-600"
                  }`}
                >
                  {product.inStock !== false ? "In Stock & Ready to Ship" : "Currently Out of Stock"}
                </span>
              </div>

              {/* Description */}
              {product.description && (
                <div className="mt-6 border-t border-slate-100 pt-6">
                  <h3 className="text-sm font-bold text-slate-800">Description</h3>
                  <p className="mt-2 text-sm text-slate-600 leading-relaxed whitespace-pre-line">
                    {product.description}
                  </p>
                </div>
              )}
            </div>

            {/* Highlights */}
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 border-t border-slate-100 pt-6">
              <div className="flex items-center gap-2 text-xs text-slate-600">
                <Truck className="h-4 w-4 text-blue-600 shrink-0" />
                <span>Fast Delivery Available</span>
              </div>
              <div className="flex items-center gap-2 text-xs text-slate-600">
                <ShieldCheck className="h-4 w-4 text-emerald-600 shrink-0" />
                <span>100% Authentic Guarantee</span>
              </div>
              <div className="flex items-center gap-2 text-xs text-slate-600">
                <RotateCcw className="h-4 w-4 text-amber-600 shrink-0" />
                <span>7-Day Return Policy</span>
              </div>
            </div>
          </div>
        </div>

        {/* Related Products */}
        {relatedProducts.length > 0 && (
          <div className="mt-12">
            <h2 className="text-xl font-bold tracking-tight text-slate-900 mb-6">
              More in {product.category}
            </h2>
            <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 gap-4">
              {relatedProducts.map((p) => (
                <ProductCard key={p.id} product={p} />
              ))}
            </div>
          </div>
        )}
      </main>

      <Footer />
    </div>
  );
}
