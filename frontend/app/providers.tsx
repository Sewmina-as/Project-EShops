"use client";

import React from "react";
import { CartProvider } from "./context/cart-context";
import ToastNotification from "./components/toast-notification";

export function Providers({ children }: { children: React.ReactNode }) {
  return (
    <CartProvider>
      {children}
      <ToastNotification />
    </CartProvider>
  );
}
