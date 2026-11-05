"use client";

import React, { useState } from "react";
import Image from "next/image";
import Link from "next/link";
import { Star, ShoppingCart, Check } from "lucide-react";
import { Product } from "../types";
import { useCart } from "../context/cart-context";

interface ProductCardProps {
  product: Product;
}

export default function ProductCard({ product }: ProductCardProps) {
  const { addToCart } = useCart();
  const [isAdded, setIsAdded] = useState(false);

  const handleAddToCart = (e: React.MouseEvent) => {
    e.preventDefault();
    e.stopPropagation();
    addToCart(product);
    setIsAdded(true);
    setTimeout(() => {
      setIsAdded(false);
    }, 1200);
  };

  const formattedPrice = new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    maximumFractionDigits: 0,
  }).format(product.price);

  // Render 5 stars based on rating
  const renderStars = (rating: number) => {
    return (
      <div className="flex items-center gap-0.5">
        {[1, 2, 3, 4, 5].map((starIndex) => (
          <Star
            key={starIndex}
            className={`h-3.5 w-3.5 ${
              starIndex <= Math.round(rating)
                ? "fill-amber-400 text-amber-400"
                : "fill-slate-200 text-slate-200"
            }`}
          />
        ))}
      </div>
    );
  };

  return (
    <div className="group relative flex flex-col justify-between rounded-xl border border-slate-200/80 bg-white p-3.5 transition-all duration-200 hover:-translate-y-1 hover:border-slate-300 hover:shadow-lg">
      <Link href={`/product/${product.id}`} className="block">
        {/* Product Image Area */}
        <div className="relative mb-3 flex h-44 w-full items-center justify-center overflow-hidden rounded-lg bg-slate-50/60 p-2 transition-colors group-hover:bg-slate-100/50">
          <Image
            src={product.imageUrl}
            alt={product.name}
            fill
            className="object-contain p-2 transition-transform duration-300 group-hover:scale-105"
            sizes="(max-width: 640px) 100vw, (max-width: 1024px) 33vw, 20vw"
          />
        </div>

        {/* Product Title */}
        <h3 className="text-sm font-semibold text-slate-800 line-clamp-2 min-h-[2.5rem] group-hover:text-blue-600 transition-colors">
          {product.name}
        </h3>

        {/* Rating and Reviews */}
        <div className="mt-1.5 flex items-center gap-1.5 text-xs text-slate-500">
          {renderStars(product.rating)}
          <span className="text-[11px] text-slate-400 font-medium">
            ({product.reviewCount})
          </span>
        </div>
      </Link>

      {/* Price & Add to Cart Action Row */}
      <div className="mt-3 flex items-center justify-between pt-2 border-t border-slate-100">
        <div className="flex items-baseline gap-1.5">
          <span className="text-base font-bold text-slate-900">
            {formattedPrice}
          </span>
          {product.originalPrice && (
            <span className="text-xs text-slate-400 line-through">
              ₹{product.originalPrice.toLocaleString("en-IN")}
            </span>
          )}
        </div>

        {/* Add to cart icon button */}
        <button
          type="button"
          onClick={handleAddToCart}
          aria-label={`Add ${product.name} to cart`}
          className={`flex h-9 w-9 items-center justify-center rounded-lg border transition-all duration-200 cursor-pointer ${
            isAdded
              ? "border-emerald-500 bg-emerald-50 text-emerald-600"
              : "border-slate-200 bg-white text-slate-700 hover:border-slate-900 hover:bg-slate-900 hover:text-white"
          }`}
        >
          {isAdded ? (
            <Check className="h-4 w-4 stroke-[2.5]" />
          ) : (
            <ShoppingCart className="h-4 w-4 stroke-[1.8]" />
          )}
        </button>
      </div>
    </div>
  );
}
