import {
  BackendBanner,
  BackendCategory,
  BackendProductResponse,
  LoginRequest,
  PageResponse,
  Product,
  ProductSearchParams,
  RegisterRequest,

  UserResponse,
} from "../types";

export const API_BASE_URL =
  process.env.NEXT_PUBLIC_API_URL?.replace(/\/$/, "") || "http://localhost:8080";

const API_V1 = `${process.env.BACKEND_API_URL || API_BASE_URL}/api/v1`;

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

let renewal: Promise<boolean> | undefined;
async function renewSession() {
  async function rotate() {
    const current = await fetch("/api/shop/users/me", {cache: "no-store"});
    if (current.ok) return true;
    if (current.status !== 401) return false;
    return (await fetch("/api/shop/auth/refresh", {method: "POST"})).ok;
  }
  renewal ??= (async () => navigator.locks ? await navigator.locks.request("kadevia-session", rotate) : await rotate())()
    .finally(() => { renewal = undefined; });
  return renewal;
}

/**
 * Generic fetch wrapper with JSON parsing and RFC 7807 problem+json error handling.
 */
export async function request<T>(
  path: string,
  options: RequestInit = {},
  requireAuth = false
): Promise<T> {
  const url = (typeof window === "undefined" ? API_V1 : "/api/shop") + path;
  const headers = new Headers(options.headers || {});

  if (!headers.has("Accept")) {
    headers.set("Accept", "application/json");
  }

  if (options.body && !(options.body instanceof FormData) && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }

  const send = () => fetch(url, { ...options, headers, signal: options.signal || AbortSignal.timeout(18000) });
  let res = await send();
  if (requireAuth && res.status === 401 && typeof window !== "undefined" && await renewSession()) res = await send();

  if (!res.ok) {
    let errorMessage = `HTTP error ${res.status}`;
    let code: string | undefined;
    let errors: FieldIssue[] | undefined;

    try {
      const errorJson = await res.json();
      errorMessage = errorJson.detail || errorJson.title || errorJson.message || errorMessage;
      code = errorJson.code;
      errors = Array.isArray(errorJson.errors) ? errorJson.errors : undefined;
      if (errors?.length) errorMessage = errors.map(issue => issue.field + " " + issue.message).join(". ");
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
    soldBy: p.soldBy,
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
    cache: "no-store",
  });
  return data.map(mapBackendProduct);
}

/**
 * Get best-selling products for the home page (calls GET /api/v1/products/best-selling?limit={limit}).
 */
export async function getBestSellingProducts(limit = 8): Promise<Product[]> {
  const data = await request<BackendProductResponse[]>(`/products/best-selling?limit=${limit}`, {
    cache: "no-store",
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
    cache: "no-store",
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
    cache: "no-store",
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
    cache: "no-store",
  });
}

/**
 * Get category details by slug (calls GET /api/v1/categories/{slug}).
 */
export async function getCategoryBySlug(slug: string): Promise<BackendCategory> {
  return await request<BackendCategory>(`/categories/${encodeURIComponent(slug)}`, {
    cache: "no-store",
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
    cache: "no-store",
  });
}

/* =========================================================================
 * AUTHENTICATION & USER ENDPOINTS
 * ========================================================================= */

/**
 * Sign in (calls POST /api/v1/auth/login).
 */
export function login(credentials: LoginRequest) {
  return request("/auth/login", {method:"POST", body:JSON.stringify(credentials)});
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

export function logout() {
  return request<void>("/auth/logout", {method:"POST"});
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
