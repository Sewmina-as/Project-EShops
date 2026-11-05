"use client";

import React, { useState } from "react";
import Link from "next/link";
import { Menu, ChevronDown, Sparkles } from "lucide-react";
import { CATEGORIES } from "../data/mock-data";

export default function NavigationBar() {
  const [dropdownOpen, setDropdownOpen] = useState(false);

  const navLinks = [
    { name: "Electronics", href: "/category/electronics" },
    { name: "Fashion", href: "/category/fashion" },
    { name: "Home & Living", href: "/category/home-living" },
    { name: "Beauty", href: "/category/beauty" },
    { name: "Sports", href: "/category/sports" },
    { name: "Toys", href: "/category/toys" },
    { name: "Books", href: "/category/books" },
    { name: "Offers", href: "/offers", isSpecial: true },
  ];

  return (
    <div className="relative border-b border-slate-200/90 bg-white">
      <div className="mx-auto flex max-w-7xl items-center px-4 sm:px-6 lg:px-8">
        {/* All Categories Button */}
        <div className="relative py-2.5">
          <button
            type="button"
            onClick={() => setDropdownOpen(!dropdownOpen)}
            className="flex items-center gap-2.5 rounded-md px-3.5 py-1.5 text-sm font-semibold text-slate-800 hover:bg-slate-100 transition-colors cursor-pointer"
            aria-expanded={dropdownOpen}
          >
            <Menu className="h-4 w-4 text-slate-700 stroke-[2.2]" />
            <span>All Categories</span>
            <ChevronDown
              className={`h-3.5 w-3.5 text-slate-500 transition-transform duration-200 ${
                dropdownOpen ? "rotate-180" : ""
              }`}
            />
          </button>

          {/* All Categories Dropdown Menu */}
          {dropdownOpen && (
            <div
              className="absolute left-0 top-full mt-1 w-60 rounded-xl border border-slate-200 bg-white py-2 shadow-xl ring-1 ring-black/5 z-50 animate-in fade-in-50"
              onMouseLeave={() => setDropdownOpen(false)}
            >
              <div className="px-3 py-1.5 text-xs font-semibold uppercase tracking-wider text-slate-400">
                Browse Departments
              </div>
              {CATEGORIES.map((cat) => (
                <Link
                  key={cat.id}
                  href={cat.href}
                  onClick={() => setDropdownOpen(false)}
                  className="flex items-center justify-between px-3.5 py-2 text-sm text-slate-700 hover:bg-slate-50 hover:text-blue-600 transition-colors"
                >
                  <span>{cat.name}</span>
                </Link>
              ))}
            </div>
          )}
        </div>

        {/* Separator */}
        <div className="mx-2 h-5 w-px bg-slate-200 hidden sm:block" />

        {/* Categories Bar Horizontal List */}
        <nav
          className="flex flex-1 items-center gap-1 sm:gap-6 overflow-x-auto py-2.5 text-sm font-medium no-scrollbar"
          aria-label="Category navigation"
        >
          {navLinks.map((link) => (
            <Link
              key={link.name}
              href={link.href}
              className={`whitespace-nowrap px-2.5 py-1 text-slate-600 hover:text-slate-900 transition-colors ${
                link.isSpecial
                  ? "font-semibold text-rose-600 hover:text-rose-700 flex items-center gap-1"
                  : ""
              }`}
            >
              {link.name}
              {link.isSpecial && (
                <span className="flex h-2 w-2 relative">
                  <span className="animate-ping absolute inline-flex h-full w-full rounded-full bg-rose-400 opacity-75"></span>
                  <span className="relative inline-flex rounded-full h-2 w-2 bg-rose-500"></span>
                </span>
              )}
            </Link>
          ))}
        </nav>
      </div>
    </div>
  );
}
