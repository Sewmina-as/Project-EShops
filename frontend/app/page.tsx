import Header from "./components/header";
import NavigationBar from "./components/navigation-bar";
import HeroSection from "./components/hero-section";
import CategorySection from "./components/category-section";
import ProductGridSection from "./components/product-grid-section";
import PromotionalBanners from "./components/promotional-banners";
import FeaturesSection from "./components/features-section";
import NewsletterSection from "./components/newsletter-section";
import Footer from "./components/footer";
import { FEATURED_PRODUCTS, BEST_SELLING_PRODUCTS } from "./data/mock-data";

export default function Home() {
  return (
    <div className="min-h-screen flex flex-col bg-[#f8fafc]">
      {/* 1. Header (Logo, Search, Account, Cart) */}
      <Header />

      {/* 2. Navigation Bar (All Categories, Category links) */}
      <NavigationBar />

      <main className="flex-1">
        {/* 3. Hero Section (Slider with Latest Gadgets promo & gadgets composition) */}
        <HeroSection />

        {/* 4. Category Section (8 circular icons with category labels) */}
        <CategorySection />

        {/* 5. Featured Products (iPhone 15, Noise Smartwatch, AirPods Pro, Running Shoes, Backpack) */}
        <ProductGridSection
          title="Featured Products"
          viewAllLink="/category/electronics"
          products={FEATURED_PRODUCTS}
        />

        {/* 6. Promotional Banners (Up to 50% Off Fashion & Up to 40% Off Home & Kitchen) */}
        <PromotionalBanners />

        {/* 7. Best Selling Products (Wireless Headphones, T-Shirt, Coffee Maker, Handbag, Smart LED TV) */}
        <ProductGridSection
          title="Best Selling Products"
          viewAllLink="/category/best-sellers"
          products={BEST_SELLING_PRODUCTS}
        />

        {/* 8. Features Section (Free Shipping, Secure Payment, Easy Returns, 24/7 Support) */}
        <FeaturesSection />

        {/* 9. Newsletter Section (Subscription banner with email input & purple button) */}
        <NewsletterSection />
      </main>

      {/* 10. Footer (ShopKart brand, links, social icons, payment method badges) */}
      <Footer />
    </div>
  );
}
