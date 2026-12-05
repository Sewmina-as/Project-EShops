// Accept local account routes only. Older bag links used the short value "cart".
export function accountDestination(next: string | null) {
  if (next === "cart") return "/cart";
  if (next && /^\/(cart|checkout|orders|wishlist|settings|seller|admin)$/.test(next)) return next;
  if (next && /^\/orders\/[A-Za-z0-9-]+$/.test(next)) return next;
  return "/";
}
