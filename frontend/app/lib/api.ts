import {
  BackendBanner,
  BackendCategory,
  BackendProductResponse,
  LoginRequest,
  PageResponse,
  Product,
  ProductSearchParams,
  RegisterRequest,
  TokenResponse,
  UserResponse,
} from "../types";

export const API_BASE_URL =
  process.env.NEXT_PUBLIC_API_URL?.replace(/\/$/, "") || "http://localhost:8080";

const API_V1 = `${API_BASE_URL}/api/v1`;

type FieldIssue = { field: string; message: string };

export class ApiError extends Error {
  status: number;
  code?: string;
  errors?: FieldIssue[];

  constructor(message: string, status: number, code?: string, errors?: FieldIssue[]) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = code;
    this.errors = errors;
  }
}

// Token storage helpers (client-side only)
export const tokenStorage = {
  getAccessToken: (): string | null => {
    if (typeof window === "undefined") return null;
    return localStorage.getItem("shopkart_access_token");
  },
  getRefreshToken: (): string | null => {
    if (typeof window === "undefined") return null;
    return localStorage.getItem("shopkart_refresh_token");
  },
  setTokens: (accessToken: string, refreshToken: string) => {
    if (typeof window === "undefined") return;
    localStorage.setItem("shopkart_access_token", accessToken);
    localStorage.setItem("shopkart_refresh_token", refreshToken);
  },
  clearTokens: () => {
    if (typeof window === "undefined") return;
    localStorage.removeItem("shopkart_access_token");
    localStorage.removeItem("shopkart_refresh_token");
  },
};

/**
 * Generic fetch wrapper with JSON parsing and RFC 7807 problem+json error handling.
 */
async function request<T>(
  path: string,
  options: RequestInit = {},
  requireAuth = false
): Promise<T> {
  const url = path.startsWith("http") ? path : `${API_V1}${path}`;
  const headers = new Headers(options.headers || {});

  if (!headers.has("Accept")) {
    headers.set("Accept", "application/json");
  }

  if (options.body && !(options.body instanceof FormData) && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }

  if (requireAuth) {
    const token = tokenStorage.getAccessToken();
    if (token) {
      headers.set("Authorization", `Bearer ${token}`);
    }
  }

  const res = await fetch(url, {
    ...options,
    headers,
  });

  if (!res.ok) {
    let errorMessage = `HTTP error ${res.status}`;
    let code: string | undefined;
    let errors: FieldIssue[] | undefined;

    try {
      const errorJson = await res.json();
      errorMessage = errorJson.detail || errorJson.title || errorJson.message || errorMessage;
      code = errorJson.code;
      errors = errorJson.errors;
    } catch {
      // Body not JSON
    }

    throw new ApiError(errorMessage, res.status, code, errors);
  }

  if (res.status === 204) {
    return {} as T;
  }

  return (await res.json()) as T;
}

// Map backend ProductResponse to frontend Product model
function mapBackendProduct(p: BackendProductResponse): Product {
  return {
    id: String(p.id),
    name: p.name,
    category: p.category || (p.categorySlug ? p.categorySlug.toUpperCase() : "General"),
    price: p.price,
    originalPrice: p.originalPrice ?? undefined,
    discountPercent: p.discountPercent,
    currency: p.currency || "LKR",
    rating: p.rating,
    reviewCount: p.reviewCount,
    imageUrl: p.imageUrl,
    inStock: p.inStock,
    featured: p.featured,
    description: p.description,
    brand: p.brand,
    categoryId: p.categoryId,
    categorySlug: p.categorySlug,
    badge: p.discountPercent && p.discountPercent > 0 ? `${p.discountPercent}% OFF` : undefined,
  };
}

/* =========================================================================
 * PRODUCTS / CATALOG ENDPOINTS
 * ========================================================================= */

/**
 * Get featured products for the home page (calls GET /api/v1/products/featured?limit={limit}).
 */
export async function getFeaturedProducts(limit = 8): Promise<Product[]> {
  const data = await request<BackendProductResponse[]>(`/products/featured?limit=${limit}`, {
    next: { revalidate: 60 },
  });
  return data.map(mapBackendProduct);
}

/**
 * Get best-selling products for the home page (calls GET /api/v1/products/best-selling?limit={limit}).
 */
export async function getBestSellingProducts(limit = 8): Promise<Product[]> {
  const data = await request<BackendProductResponse[]>(`/products/best-selling?limit=${limit}`, {
    next: { revalidate: 60 },
  });
  return data.map(mapBackendProduct);
}

/**
 * Search/filter catalog products with pagination (calls GET /api/v1/products).
 */
export async function getProducts(
  params: ProductSearchParams = {}
): Promise<PageResponse<Product>> {
  const searchParams = new URLSearchParams();

  if (params.q) searchParams.set("q", params.q);
  if (params.category) searchParams.set("category", params.category);
  if (params.minPrice !== undefined) searchParams.set("minPrice", params.minPrice.toString());
  if (params.maxPrice !== undefined) searchParams.set("maxPrice", params.maxPrice.toString());
  if (params.minRating !== undefined) searchParams.set("minRating", params.minRating.toString());
  if (params.featured !== undefined) searchParams.set("featured", params.featured.toString());
  if (params.inStock !== undefined) searchParams.set("inStock", params.inStock.toString());
  if (params.sort) searchParams.set("sort", params.sort);
  if (params.page !== undefined) searchParams.set("page", params.page.toString());
  if (params.size !== undefined) searchParams.set("size", params.size.toString());

  const queryString = searchParams.toString();
  const path = queryString ? `/products?${queryString}` : "/products";

  const rawPage = await request<PageResponse<BackendProductResponse>>(path, {
    next: { revalidate: 60 },
  });

  return {
    ...rawPage,
    items: rawPage.items.map(mapBackendProduct),
  };
}

/**
 * Get a single product by ID (calls GET /api/v1/products/{id}).
 */
export async function getProductById(id: string | number): Promise<Product> {
  const data = await request<BackendProductResponse>(`/products/${id}`, {
    next: { revalidate: 60 },
  });
  return mapBackendProduct(data);
}

/* =========================================================================
 * CATEGORIES ENDPOINTS
 * ========================================================================= */

/**
 * List all active categories with product counts (calls GET /api/v1/categories).
 */
export async function getCategories(): Promise<BackendCategory[]> {
  return await request<BackendCategory[]>("/categories", {
    next: { revalidate: 300 },
  });
}

/**
 * Get category details by slug (calls GET /api/v1/categories/{slug}).
 */
export async function getCategoryBySlug(slug: string): Promise<BackendCategory> {
  return await request<BackendCategory>(`/categories/${encodeURIComponent(slug)}`, {
    next: { revalidate: 300 },
  });
}

/* =========================================================================
 * BANNERS ENDPOINTS
 * ========================================================================= */

/**
 * List live marketing banners (calls GET /api/v1/banners?placement=HERO|PROMO).
 */
export async function getBanners(placement?: "HERO" | "PROMO"): Promise<BackendBanner[]> {
  const query = placement ? `?placement=${placement}` : "";
  return await request<BackendBanner[]>(`/banners${query}`, {
    next: { revalidate: 60 },
  });
}

/* =========================================================================
 * AUTHENTICATION & USER ENDPOINTS
 * ========================================================================= */

/**
 * Sign in (calls POST /api/v1/auth/login).
 */
export async function login(credentials: LoginRequest): Promise<TokenResponse> {
  const tokens = await request<TokenResponse>("/auth/login", {
    method: "POST",
    body: JSON.stringify(credentials),
  });
  tokenStorage.setTokens(tokens.accessToken, tokens.refreshToken);
  return tokens;
}

/**
 * Register a customer (calls POST /api/v1/auth/register).
 */
export async function register(data: RegisterRequest): Promise<UserResponse> {
  return await request<UserResponse>("/auth/register", {
    method: "POST",
    body: JSON.stringify(data),
  });
}

/**
 * Rotate refresh token (calls POST /api/v1/auth/refresh).
 */
export async function refreshToken(): Promise<TokenResponse> {
  const currentRefreshToken = tokenStorage.getRefreshToken();
  if (!currentRefreshToken) {
    throw new ApiError("No refresh token stored", 401, "UNAUTHORIZED");
  }

  const tokens = await request<TokenResponse>("/auth/refresh", {
    method: "POST",
    body: JSON.stringify({ refreshToken: currentRefreshToken }),
  });

  tokenStorage.setTokens(tokens.accessToken, tokens.refreshToken);
  return tokens;
}

/**
 * Revoke session (calls POST /api/v1/auth/logout).
 */
export async function logout(): Promise<void> {
  const currentRefreshToken = tokenStorage.getRefreshToken();
  if (currentRefreshToken) {
    try {
      await request<void>("/auth/logout", {
        method: "POST",
        body: JSON.stringify({ refreshToken: currentRefreshToken }),
      });
    } catch {
      // Continue clearing client tokens even if server logout errored
    }
  }
  tokenStorage.clearTokens();
}

/**
 * Get current authenticated user profile (calls GET /api/v1/users/me).
 */
export async function getCurrentUser(): Promise<UserResponse> {
  return await request<UserResponse>("/users/me", {}, true);
}

export function subscribeToNewsletter(email: string): Promise<{ message: string }> {
  return request("/newsletter/subscribers", {
    method: "POST",
    body: JSON.stringify({ email }),
  });
}

export function submitNewsletterToken(action: "confirm" | "unsubscribe", token: string): Promise<void> {
  return request("/newsletter/" + action, {
    method: "POST",
    body: JSON.stringify({ token }),
  });
}
