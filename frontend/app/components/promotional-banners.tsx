"use client";

import React from "react";
import Image from "next/image";
import Link from "next/link";
import { ArrowRight } from "lucide-react";

export default function PromotionalBanners() {
  return (
    <section className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8 py-5" aria-label="Promotions and deals">
      <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
        {/* Banner 1: Fashion Collection */}
        <div className="relative overflow-hidden rounded-2xl bg-[#fdf0e6] border border-orange-200/50 p-6 sm:p-8 flex items-center justify-between transition-transform duration-300 hover:shadow-md">
          {/* Left Text */}
          <div className="z-10 max-w-[55%] space-y-2.5">
            <span className="text-xs font-bold uppercase tracking-wider text-orange-700/80">
              LIMITED TIME OFFER
            </span>
            <h3 className="text-2xl sm:text-3xl font-extrabold text-slate-900 tracking-tight leading-tight">
              Up to 50% Off
            </h3>
            <p className="text-sm font-medium text-slate-600">
              On Fashion Collection
            </p>
            <div className="pt-2">
              <Link
                href="/category/fashion"
                className="inline-flex items-center gap-1.5 rounded-full bg-[#0c1427] px-4 py-2 text-xs sm:text-sm font-semibold text-white shadow-xs transition-all hover:bg-slate-800 hover:gap-2.5 cursor-pointer"
              >
                <span>Shop Fashion</span>
                <ArrowRight className="h-3.5 w-3.5" />
              </Link>
            </div>
          </div>

          {/* Right Image Composition */}
          <div className="relative w-40 sm:w-56 h-36 sm:h-44 shrink-0">
            <Image
              src="https://images.unsplash.com/photo-1489987707025-afc232f7ea0f?auto=format&fit=crop&w=600&q=80"
              alt="Fashion Collection"
              fill
              className="object-contain drop-shadow-md"
              sizes="(max-width: 640px) 160px, 220px"
            />
          </div>
        </div>

        {/* Banner 2: Home & Kitchen Essentials */}
        <div className="relative overflow-hidden rounded-2xl bg-[#e8f2fc] border border-sky-200/50 p-6 sm:p-8 flex items-center justify-between transition-transform duration-300 hover:shadow-md">
          {/* Left Text */}
          <div className="z-10 max-w-[55%] space-y-2.5">
            <span className="text-xs font-bold uppercase tracking-wider text-sky-700/80">
              BEST DEALS
            </span>
            <h3 className="text-2xl sm:text-3xl font-extrabold text-slate-900 tracking-tight leading-tight">
              Home & Kitchen<br />Essentials
            </h3>
            <p className="text-sm font-medium text-slate-600">
              Up to 40% Off
            </p>
            <div className="pt-2">
              <Link
                href="/category/home-living"
                className="inline-flex items-center gap-1.5 rounded-full bg-[#0c1427] px-4 py-2 text-xs sm:text-sm font-semibold text-white shadow-xs transition-all hover:bg-slate-800 hover:gap-2.5 cursor-pointer"
              >
                <span>Shop Now</span>
                <ArrowRight className="h-3.5 w-3.5" />
              </Link>
            </div>
          </div>

          {/* Right Image Composition */}
          <div className="relative w-40 sm:w-56 h-36 sm:h-44 shrink-0">
            <Image
              src="https://images.unsplash.com/photo-1556911220-e15b29be8c8f?auto=format&fit=crop&w=600&q=80"
              alt="Home and Kitchen Essentials"
              fill
              className="object-contain drop-shadow-md"
              sizes="(max-width: 640px) 160px, 220px"
            />
          </div>
        </div>
      </div>
    </section>
  );
}
