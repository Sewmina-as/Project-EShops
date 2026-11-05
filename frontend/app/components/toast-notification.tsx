"use client";

import React from "react";
import { CheckCircle2, X } from "lucide-react";
import { useCart } from "../context/cart-context";

export default function ToastNotification() {
  const { toastMessage, clearToast } = useCart();

  if (!toastMessage) return null;

  return (
    <div
      role="status"
      aria-live="polite"
      className="fixed bottom-6 right-6 z-50 flex items-center gap-3 rounded-xl bg-slate-900 px-5 py-3.5 text-white shadow-2xl transition-all duration-300 animate-in fade-in slide-in-from-bottom-5"
    >
      <CheckCircle2 className="h-5 w-5 text-emerald-400 shrink-0" />
      <span className="text-sm font-medium">{toastMessage}</span>
      <button
        onClick={clearToast}
        aria-label="Close notification"
        className="ml-2 text-slate-400 hover:text-white transition-colors"
      >
        <X className="h-4 w-4" />
      </button>
    </div>
  );
}
