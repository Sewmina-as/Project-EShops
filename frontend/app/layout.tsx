import type { Metadata } from "next";
import "./globals.css";
import { Providers } from "./providers";

export const metadata: Metadata = {
  icons: {icon:"/kadevia.png"},
  title: "Kadevia - Online Shopping for Electronics, Fashion, Home & More",
  description:
    "Kadevia is your one-stop shop for everything you need. Latest gadgets, fashion collections, home essentials and unbeatable deals.",
};

export default function RootLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return (
    <html lang="en">
      <body className="min-h-screen bg-[#f8fafc] text-slate-800 antialiased selection:bg-blue-100 selection:text-blue-900">
        <Providers>{children}</Providers>
      </body>
    </html>
  );
}
