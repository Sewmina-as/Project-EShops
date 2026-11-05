"use client";

import React, { createContext, useContext, useState, useEffect } from "react";
import { Product } from "../types";

interface CartContextType {
  cartCount: number;
  cartItems: { product: Product; quantity: number }[];
  addToCart: (product: Product) => void;
  removeFromCart: (productId: string) => void;
  toastMessage: string | null;
  clearToast: () => void;
}

const CartContext = createContext<CartContextType | undefined>(undefined);

export function CartProvider({ children }: { children: React.ReactNode }) {
  // Start with 3 items as displayed in the screenshot design
  const [cartCount, setCartCount] = useState<number>(3);
  const [cartItems, setCartItems] = useState<{ product: Product; quantity: number }[]>([]);
  const [toastMessage, setToastMessage] = useState<string | null>(null);

  const addToCart = (product: Product) => {
    setCartCount((prev) => prev + 1);
    setCartItems((prev) => {
      const existing = prev.find((item) => item.product.id === product.id);
      if (existing) {
        return prev.map((item) =>
          item.product.id === product.id
            ? { ...item, quantity: item.quantity + 1 }
            : item
        );
      }
      return [...prev, { product, quantity: 1 }];
    });

    setToastMessage(`"${product.name}" added to cart!`);
  };

  const removeFromCart = (productId: string) => {
    setCartItems((prev) => {
      const item = prev.find((i) => i.product.id === productId);
      if (item) {
        setCartCount((c) => Math.max(0, c - item.quantity));
      }
      return prev.filter((i) => i.product.id !== productId);
    });
  };

  const clearToast = () => {
    setToastMessage(null);
  };

  useEffect(() => {
    if (toastMessage) {
      const timer = setTimeout(() => {
        setToastMessage(null);
      }, 3000);
      return () => clearTimeout(timer);
    }
  }, [toastMessage]);

  return (
    <CartContext.Provider
      value={{
        cartCount,
        cartItems,
        addToCart,
        removeFromCart,
        toastMessage,
        clearToast,
      }}
    >
      {children}
    </CartContext.Provider>
  );
}

export function useCart() {
  const context = useContext(CartContext);
  if (!context) {
    throw new Error("useCart must be used within a CartProvider");
  }
  return context;
}
