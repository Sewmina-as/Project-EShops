export interface Product {
  soldBy?: string;
  id: string;
  name: string;
  category: string;
  price: number;
  originalPrice?: number;
  rating: number;
  reviewCount: number | string;
  imageUrl: string;
  badge?: string;
  discountPercent?: number | null;
  currency?: string;
  featured?: boolean;
  description?: string | null;
  brand?: string | null;
  categoryId?: number | null;
  categorySlug?: string | null;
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

/** The API returns a numeric ID. The storefront uses strings for both catalog and demo product IDs. */
export interface BackendProductResponse {
  id: number;
  name: string;
  description: string | null;
  brand: string | null;
  price: number;
  originalPrice: number | null;
  discountPercent: number | null;
  currency: string;
  imageUrl: string;
  categoryId: number | null;
  category: string | null;
  categorySlug: string | null;
  rating: number;
  reviewCount: number;
  inStock: boolean;
  featured: boolean;
  soldBy: string;
  storeSlug: string | null;
}

export interface ProductSearchParams {
  q?: string;
  category?: string;
  minPrice?: number;
  maxPrice?: number;
  minRating?: number;
  featured?: boolean;
  inStock?: boolean;
  sort?: "NEWEST" | "PRICE_ASC" | "PRICE_DESC" | "RATING" | "POPULAR" | "NAME_ASC";
  page?: number;
  size?: number;
}

export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
  hasNext: boolean;
}

export interface BackendCategory {
  id: number;
  slug: string;
  name: string;
  imageUrl: string | null;
  displayOrder: number;
  active: boolean;
  productCount: number;
}

export interface BackendBanner {
  id: number;
  placement: "HERO" | "PROMO";
  badge: string | null;
  title: string;
  subtitle: string | null;
  buttonText: string | null;
  linkUrl: string;
  imageUrl: string;
  backgroundColor: string | null;
  displayOrder: number;
  active: boolean;
  startsAt: string | null;
  endsAt: string | null;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegisterRequest extends LoginRequest {
  fullName: string;
}

export interface TokenResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  refreshToken: string;
}

export interface UserResponse {
  id: string;
  email: string;
  fullName: string;
  roles: string[];
  createdAt: string;
}
