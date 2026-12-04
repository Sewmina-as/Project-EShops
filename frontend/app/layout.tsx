import type { Metadata } from "next";
import "./globals.css";
import "./retail.css";
import { Providers } from "./providers";

export const metadata: Metadata = {
  icons: {icon:"/kadevia.png"},
  title: "Kadevia | The Sri Lankan Marketplace",
  description:
    "Shop independent sellers, compare products in Sri Lankan rupees and follow your order from checkout to delivery.",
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
