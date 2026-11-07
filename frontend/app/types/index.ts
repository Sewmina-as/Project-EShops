  export interface Product {
  id: string;
  name: string;
  category: string;
  price: number;
  originalPrice?: number;
  rating: number;
  reviewCount: number | string;
  imageUrl: string;
  badge?: string;
  inStock?: boolean;
}

export interface CategoryItem {
  id: string;
  name: string;
  iconName: string;
  bgColor: string;
  iconColor: string;
  href: string;
}

export interface HeroSlide {
  id: string;
  tag: string;
  title: string;
  subtitle: string;
  ctaText: string;
  ctaLink: string;
  bgGradient: string;
  images: {
    headphones?: string;
    phone?: string;
    watch?: string;
    laptop?: string;
    main?: string;
  };
}

export interface FeatureItem {
  id: string;
  iconName: "truck" | "shield" | "returns" | "support";
  title: string;
  subtitle: string;
}
