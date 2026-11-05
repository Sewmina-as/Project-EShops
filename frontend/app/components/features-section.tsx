"use client";

import React from "react";
import { Truck, ShieldCheck, RefreshCw, Headphones } from "lucide-react";

export default function FeaturesSection() {
  const features = [
    {
      icon: <Truck className="h-6 w-6 text-slate-800" />,
      title: "Free Shipping",
      desc: "On orders above ₹499",
    },
    {
      icon: <ShieldCheck className="h-6 w-6 text-slate-800" />,
      title: "Secure Payment",
      desc: "100% secure checkout",
    },
    {
      icon: <RefreshCw className="h-6 w-6 text-slate-800" />,
      title: "Easy Returns",
      desc: "7-day return policy",
    },
    {
      icon: <Headphones className="h-6 w-6 text-slate-800" />,
      title: "24/7 Support",
      desc: "Dedicated customer support",
    },
  ];

  return (
    <section className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8 py-8" aria-label="Customer assurances">
      <div className="rounded-2xl border border-slate-200/80 bg-white p-6 sm:p-8 shadow-xs">
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-6 lg:gap-8 divide-y sm:divide-y-0 lg:divide-x divide-slate-100">
          {features.map((item, index) => (
            <div
              key={index}
              className={`flex items-center gap-4 ${
                index !== 0 ? "pt-4 sm:pt-0 lg:pl-6" : ""
              }`}
            >
              <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-xl bg-slate-50 border border-slate-100">
                {item.icon}
              </div>
              <div>
                <h4 className="text-sm font-bold text-slate-900">{item.title}</h4>
                <p className="text-xs text-slate-500 mt-0.5">{item.desc}</p>
              </div>
            </div>
          ))}
        </div>
      </div>
    </section>
  );
}
