"use client";

import React, { useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { Search, User, ShoppingCart, Menu, X, ChevronDown } from "lucide-react";
import { useCart } from "../context/cart-context";

export default function Header() {
  const router = useRouter();
  const { cartCount } = useCart();
  const [searchTerm, setSearchTerm] = useState("");
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [accountMenuOpen, setAccountMenuOpen] = useState(false);

  const handleSearchSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (searchTerm.trim()) {
      router.push(`/search?q=${encodeURIComponent(searchTerm.trim())}`);
    }
  };

  return (
    <header className="sticky top-0 z-40 w-full border-b border-slate-200/80 bg-white shadow-xs">
      <div className="mx-auto flex max-w-7xl items-center justify-between gap-4 px-4 py-3 sm:px-6 lg:px-8">
        {/* Logo */}
        <div className="flex items-center gap-3">
          <button
            type="button"
            className="inline-flex items-center justify-center rounded-lg p-2 text-slate-700 hover:bg-slate-100 lg:hidden"
            onClick={() => setMobileMenuOpen(!mobileMenuOpen)}
            aria-label="Toggle navigation menu"
          >
            {mobileMenuOpen ? <X className="h-6 w-6" /> : <Menu className="h-6 w-6" />}
          </button>

          <Link href="/" className="flex items-center gap-1.5 focus:outline-hidden">
            <span className="text-2xl font-black tracking-tight text-slate-900 transition-opacity hover:opacity-90">
              Shop<span className="text-blue-600">Kart</span>
            </span>
          </Link>
        </div>

        {/* Search Bar */}
        <form
          onSubmit={handleSearchSubmit}
          className="relative hidden flex-1 max-w-2xl sm:flex items-center"
          role="search"
        >
          <div className="relative w-full">
            <input
              type="text"
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
              placeholder="Search for products, brands and more..."
              className="w-full rounded-md border border-slate-300 bg-slate-50/50 py-2.5 pl-4 pr-14 text-sm text-slate-900 placeholder-slate-400 transition-colors focus:border-slate-800 focus:bg-white focus:outline-hidden"
            />
            <button
              type="submit"
              aria-label="Search"
              className="absolute inset-y-0 right-0 flex items-center justify-center rounded-r-md bg-[#0e1726] px-4 text-white hover:bg-slate-800 transition-colors cursor-pointer"
            >
              <Search className="h-4 w-4" />
            </button>
          </div>
        </form>

        {/* Right Actions: Account & Cart */}
        <div className="flex items-center gap-3 sm:gap-6">
          {/* Account */}
          <div className="relative">
            <button
              type="button"
              onClick={() => setAccountMenuOpen(!accountMenuOpen)}
              className="flex items-center gap-2 rounded-lg py-1.5 px-2 text-slate-700 hover:bg-slate-100 transition-colors text-sm font-medium"
              aria-expanded={accountMenuOpen}
              aria-haspopup="true"
            >
              <User className="h-5 w-5 text-slate-700 stroke-[1.8]" />
              <span className="hidden sm:inline">Account</span>
            </button>

            {accountMenuOpen && (
              <div
                className="absolute right-0 mt-2 w-48 rounded-xl border border-slate-200 bg-white py-2 shadow-lg ring-1 ring-black/5 z-50 animate-in fade-in-50 zoom-in-95"
                onMouseLeave={() => setAccountMenuOpen(false)}
              >
                <div className="px-4 py-2 border-b border-slate-100">
                  <p className="text-xs text-slate-500">Welcome to ShopKart</p>
                  <p className="text-sm font-semibold text-slate-800">My Account</p>
                </div>
                <Link
                  href="/orders"
                  className="block px-4 py-2 text-sm text-slate-700 hover:bg-slate-50 hover:text-blue-600"
                  onClick={() => setAccountMenuOpen(false)}
                >
                  My Orders
                </Link>
                <Link
                  href="/wishlist"
                  className="block px-4 py-2 text-sm text-slate-700 hover:bg-slate-50 hover:text-blue-600"
                  onClick={() => setAccountMenuOpen(false)}
                >
                  Wishlist
                </Link>
                <Link
                  href="/settings"
                  className="block px-4 py-2 text-sm text-slate-700 hover:bg-slate-50 hover:text-blue-600"
                  onClick={() => setAccountMenuOpen(false)}
                >
                  Settings & Profile
                </Link>
                <div className="border-t border-slate-100 my-1"></div>
                <Link
                  href="/login"
                  className="block px-4 py-2 text-sm font-medium text-blue-600 hover:bg-blue-50"
                  onClick={() => setAccountMenuOpen(false)}
                >
                  Sign In / Register
                </Link>
              </div>
            )}
          </div>

          {/* Cart */}
          <Link
            href="/cart"
            className="flex items-center gap-2 rounded-lg py-1.5 px-2 text-slate-700 hover:bg-slate-100 transition-colors text-sm font-medium relative group"
            aria-label={`Shopping cart with ${cartCount} items`}
          >
            <div className="relative">
              <ShoppingCart className="h-5 w-5 text-slate-700 stroke-[1.8]" />
              {cartCount > 0 && (
                <span className="absolute -top-2 -right-2 flex h-4 min-w-4 items-center justify-center rounded-full bg-rose-500 px-1 text-[10px] font-bold text-white shadow-xs animate-in zoom-in-75">
                  {cartCount}
                </span>
              )}
            </div>
            <span className="hidden sm:inline">Cart</span>
          </Link>
        </div>
      </div>

      {/* Mobile Search Bar Row */}
      <div className="block sm:hidden px-4 pb-3">
        <form onSubmit={handleSearchSubmit} className="relative flex items-center">
          <input
            type="text"
            value={searchTerm}
            onChange={(e) => setSearchTerm(e.target.value)}
            placeholder="Search products, brands..."
            className="w-full rounded-md border border-slate-300 bg-slate-50 py-2 pl-3 pr-12 text-sm text-slate-900 focus:border-slate-800 focus:outline-hidden"
          />
          <button
            type="submit"
            aria-label="Search"
            className="absolute inset-y-0 right-0 flex items-center justify-center rounded-r-md bg-[#0e1726] px-3.5 text-white"
          >
            <Search className="h-4 w-4" />
          </button>
        </form>
      </div>

      {/* Mobile Drawer Menu */}
      {mobileMenuOpen && (
        <div className="border-t border-slate-200 bg-white px-4 py-3 lg:hidden">
          <nav className="flex flex-col space-y-2">
            <Link
              href="/"
              className="rounded-md px-3 py-2 text-sm font-medium text-slate-900 hover:bg-slate-100"
              onClick={() => setMobileMenuOpen(false)}
            >
              Home
            </Link>
            <Link
              href="/category/electronics"
              className="rounded-md px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-100"
              onClick={() => setMobileMenuOpen(false)}
            >
              Electronics
            </Link>
            <Link
              href="/category/fashion"
              className="rounded-md px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-100"
              onClick={() => setMobileMenuOpen(false)}
            >
              Fashion
            </Link>
            <Link
              href="/category/home-living"
              className="rounded-md px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-100"
              onClick={() => setMobileMenuOpen(false)}
            >
              Home & Living
            </Link>
            <Link
              href="/category/beauty"
              className="rounded-md px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-100"
              onClick={() => setMobileMenuOpen(false)}
            >
              Beauty
            </Link>
            <Link
              href="/category/sports"
              className="rounded-md px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-100"
              onClick={() => setMobileMenuOpen(false)}
            >
              Sports
            </Link>
            <Link
              href="/category/toys"
              className="rounded-md px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-100"
              onClick={() => setMobileMenuOpen(false)}
            >
              Toys
            </Link>
            <Link
              href="/category/books"
              className="rounded-md px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-100"
              onClick={() => setMobileMenuOpen(false)}
            >
              Books
            </Link>
            <Link
              href="/offers"
              className="rounded-md px-3 py-2 text-sm font-medium text-rose-600 hover:bg-rose-50"
              onClick={() => setMobileMenuOpen(false)}
            >
              Offers %
            </Link>
          </nav>
        </div>
      )}
    </header>
  );
}
