"use client";

import { useEffect, useState } from "react";
import "./productList.css";

export interface Product {
  id: number | string;
  name: string;
  price: number;
  image_url?: string;
  category?: string;
  rating?: number;
}

interface ProductListProps {
  title?: string;
  currency?: string;
  onAddToCart?: (product: Product) => void;
}

const API_URL = process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8000";

function ProductList({
  title = "Featured Products",
  currency = "USD",
  onAddToCart,
}: ProductListProps) {
  const [products, setProducts] = useState<Product[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [attempt, setAttempt] = useState(0);
  useEffect(() => {
    const controller = new AbortController();
    async function readProducts() {
      const res = await fetch(`${API_URL}/products`, { signal: controller.signal });
      if (!res.ok) throw new Error(`Server responded with ${res.status}`);
      return (await res.json()) as Product[];
    }
    void readProducts().then((items) => {
      if (!controller.signal.aborted) setProducts(items);
    }).catch(() => {
      if (!controller.signal.aborted) setError("We couldn't load the products. Please try again.");
    }).finally(() => {
      if (!controller.signal.aborted) setLoading(false);
    });
    return () => controller.abort();
  }, [attempt]);

  const formatPrice = (value: number) =>
    new Intl.NumberFormat("en-US", { style: "currency", currency }).format(value);

  return (
    <section className="products" aria-labelledby="products-title">
      <div className="products-container">
        <header className="products-header">
          <h2 id="products-title">{title}</h2>
          {!loading && !error && (
            <span className="products-count">{products.length} items</span>
          )}
        </header>

        {/* Loading */}
        {loading && (
          <div className="products-grid" aria-busy="true">
            {Array.from({ length: 8 }).map((_, i) => (
              <div className="product-card product-card--skeleton" key={i}>
                <div className="product-card__image" />
                <div className="product-card__body">
                  <div className="skeleton-line" />
                  <div className="skeleton-line skeleton-line--short" />
                </div>
              </div>
            ))}
          </div>
        )}

        {/* Error */}
        {!loading && error && (
          <div className="products-state" role="alert">
            <p>{error}</p>
            <button className="products-btn" onClick={() => {
              setLoading(true);
              setError(null);
              setAttempt((previous) => previous + 1);
            }}>
              Try again
            </button>
          </div>
        )}

        {/* Empty */}
        {!loading && !error && products.length === 0 && (
          <div className="products-state">
            <p>No products available right now.</p>
          </div>
        )}

        {/* List */}
        {!loading && !error && products.length > 0 && (
          <div className="products-grid">
            {products.map((product) => (
              <article className="product-card" key={product.id}>
                <div className="product-card__image">
                  {product.image_url ? (
                    // eslint-disable-next-line @next/next/no-img-element
                    <img src={product.image_url} alt={product.name} loading="lazy" />
                  ) : (
                    <span className="product-card__placeholder">No image</span>
                  )}
                  {product.category && (
                    <span className="product-card__tag">{product.category}</span>
                  )}
                </div>

                <div className="product-card__body">
                  <h3 className="product-card__name">{product.name}</h3>

                  <div className="product-card__meta">
                    <span className="product-card__price">{formatPrice(product.price)}</span>
                    {product.rating !== undefined && (
                      <span className="product-card__rating">★ {product.rating.toFixed(1)}</span>
                    )}
                  </div>

                  <button
                    className="products-btn"
                    onClick={() => onAddToCart?.(product)}
                  >
                    Add to cart
                  </button>
                </div>
              </article>
            ))}
          </div>
        )}
      </div>
    </section>
  );
}

export default ProductList;