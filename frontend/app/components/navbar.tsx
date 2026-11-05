"use client";

import { useState } from "react";
import type { FormEvent, ReactNode } from "react";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import "../css/navbar.css";

interface NavLinkItem {
  href: string;
  label: string;
  icon: ReactNode;
  exact?: boolean;
}

interface NavbarProps {
  cartCount?: number;
}

const Svg = ({ children, stroke = false }: { children: ReactNode; stroke?: boolean }) => (
  <svg viewBox="0 0 24 24" aria-hidden="true" className={stroke ? "stroke" : ""}>
    {children}
  </svg>
);

const LINKS: NavLinkItem[] = [
  {
    href: "/",
    label: "Home",
    exact: true,
    icon: <Svg><path d="M12 3 2 12h3v8h5v-5h4v5h5v-8h3L12 3z" /></Svg>,
  },
  {
    href: "/shop",
    label: "Shop",
    icon: (
      <Svg>
        <path d="M4 7h16l-1.2 12.2a1.5 1.5 0 0 1-1.5 1.3H6.7a1.5 1.5 0 0 1-1.5-1.3L4 7z" />
        <path d="M8.5 9V6.5a3.5 3.5 0 0 1 7 0V9" className="cut" />
      </Svg>
    ),
  },
  {
    href: "/categories",
    label: "Categories",
    icon: (
      <Svg>
        <rect x="3" y="3" width="8" height="8" rx="2" />
        <rect x="13" y="3" width="8" height="8" rx="2" />
        <rect x="3" y="13" width="8" height="8" rx="2" />
        <rect x="13" y="13" width="8" height="8" rx="2" />
      </Svg>
    ),
  },
  {
    href: "/deals",
    label: "Deals",
    icon: (
      <Svg>
        <path d="M13 2 4 14h6l-1 8 9-12h-6l1-8z" />
      </Svg>
    ),
  },
];

function Navbar({ cartCount = 0 }: NavbarProps) {
  const pathname = usePathname();
  const router = useRouter();
  const [query, setQuery] = useState("");

  const isActive = (href: string, exact?: boolean) =>
    exact ? pathname === href : pathname.startsWith(href);

  const handleSearch = (e: FormEvent) => {
    e.preventDefault();
    const q = query.trim();
    if (q) router.push(`/search?q=${encodeURIComponent(q)}`);
  };

  return (
    <header className="navbar">
      <div className="navbar-container">
        {/* Logo */}
        <Link href="/" className="navbar-logo" aria-label="ShopEase home">
          <span className="navbar-logo__mark">S</span>
          <span className="navbar-logo__text">ShopEase</span>
        </Link>

        {/* Navigation links (becomes a bottom dock on mobile) */}
        <nav aria-label="Main navigation">
          <ul className="navbar-links">
            {LINKS.map(({ href, label, icon, exact }) => {
              const active = isActive(href, exact);
              return (
                <li key={href}>
                  <Link
                    href={href}
                    className={`navbar-link${active ? " is-active" : ""}`}
                    aria-current={active ? "page" : undefined}
                  >
                    {icon}
                    <span className="navbar-link__label">{label}</span>
                  </Link>
                </li>
              );
            })}
          </ul>
        </nav>

        {/* Search */}
        <form className="navbar-search" role="search" onSubmit={handleSearch}>
          <input
            type="text"
            placeholder="Search products..."
            aria-label="Search products"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />
          <button type="submit" aria-label="Search">
            <Svg stroke>
              <circle cx="10.5" cy="10.5" r="6.5" />
              <path d="m15.5 15.5 5 5" />
            </Svg>
          </button>
        </form>

        {/* Actions */}
        <div className="navbar-actions">
          <Link href="/cart" className="navbar-action" aria-label="Cart">
            <Svg>
              <path d="M3 4h2.5l2.2 10.5h10.6L20.5 7H7" />
              <circle cx="9" cy="19" r="1.8" />
              <circle cx="17" cy="19" r="1.8" />
            </Svg>
            <span className="navbar-action__label">Cart</span>
            {cartCount > 0 && (
              <span className="navbar-badge">{cartCount > 99 ? "99+" : cartCount}</span>
            )}
          </Link>

          <Link href="/account" className="navbar-action" aria-label="Account">
            <Svg>
              <circle cx="12" cy="7.5" r="4.5" />
              <path d="M3 21c0-5 4-7.5 9-7.5s9 2.5 9 7.5z" />
            </Svg>
            <span className="navbar-action__label">Account</span>
          </Link>
        </div>
      </div>
    </header>
  );
}

export default Navbar;