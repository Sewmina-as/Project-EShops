"use client";

import React from "react";
import Link from "next/link";
import {
  Laptop,
  Shirt,
  Armchair,
  Sparkles,
  Footprints,
  Baby,
  BookOpen,
  ShoppingBasket,
} from "lucide-react";

interface CategoryDisplay {
  id: string;
  name: string;
  href: string;
  bgCircle: string;
  iconColor: string;
  icon: React.ReactNode;
}

const CATEGORIES_DATA: CategoryDisplay[] = [
  {
    id: "electronics",
    name: "Electronics",
    href: "/category/electronics",
    bgCircle: "bg-[#e1f5fe]",
    iconColor: "text-[#0288d1]",
    icon: <Laptop className="h-6 w-6 stroke-[1.9]" />,
  },
  {
    id: "fashion",
    name: "Fashion",
    href: "/category/fashion",
    bgCircle: "bg-[#ffebee]",
    iconColor: "text-[#e53935]",
    icon: <Shirt className="h-6 w-6 stroke-[1.9]" />,
  },
  {
    id: "home-living",
    name: "Home & Living",
    href: "/category/home-living",
    bgCircle: "bg-[#e0f2f1]",
    iconColor: "text-[#00897b]",
    icon: <Armchair className="h-6 w-6 stroke-[1.9]" />,
  },
  {
    id: "beauty",
    name: "Beauty",
    href: "/category/beauty",
    bgCircle: "bg-[#fce4ec]",
    iconColor: "text-[#d81b60]",
    icon: <Sparkles className="h-6 w-6 stroke-[1.9]" />,
  },
  {
    id: "sports",
    name: "Sports",
    href: "/category/sports",
    bgCircle: "bg-[#e3f2fd]",
    iconColor: "text-[#1e88e5]",
    icon: <Footprints className="h-6 w-6 stroke-[1.9]" />,
  },
  {
    id: "toys",
    name: "Toys",
    href: "/category/toys",
    bgCircle: "bg-[#fff3e0]",
    iconColor: "text-[#fb8c00]",
    icon: <Baby className="h-6 w-6 stroke-[1.9]" />,
  },
  {
    id: "books",
    name: "Books",
    href: "/category/books",
    bgCircle: "bg-[#e8f5e9]",
    iconColor: "text-[#43a047]",
    icon: <BookOpen className="h-6 w-6 stroke-[1.9]" />,
  },
  {
    id: "grocery",
    name: "Grocery",
    href: "/category/grocery",
    bgCircle: "bg-[#fff8e1]",
    iconColor: "text-[#ff8f00]",
    icon: <ShoppingBasket className="h-6 w-6 stroke-[1.9]" />,
  },
];

export default function CategorySection() {
  return (
    <section className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8 py-6" aria-label="Product categories">
      <div className="grid grid-cols-4 sm:grid-cols-8 gap-4 sm:gap-6 text-center">
        {CATEGORIES_DATA.map((cat) => (
          <Link
            key={cat.id}
            href={cat.href}
            className="group flex flex-col items-center focus:outline-hidden"
          >
            {/* Circle Icon Container */}
            <div
              className={`flex h-16 w-16 sm:h-20 sm:w-20 items-center justify-center rounded-full ${cat.bgCircle} ${cat.iconColor} shadow-2xs transition-all duration-300 group-hover:scale-110 group-hover:shadow-md cursor-pointer`}
            >
              {cat.icon}
            </div>

            {/* Label */}
            <span className="mt-2.5 text-xs sm:text-sm font-medium text-slate-700 group-hover:text-slate-950 transition-colors">
              {cat.name}
            </span>
          </Link>
        ))}
      </div>
    </section>
  );
}
