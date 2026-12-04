// Only substitute the original seeded demo photographs. Vendor uploads keep their URL.
export function productPhoto(url: string) {
  const match = /^https:\/\/picsum\.photos\/seed\/shopkart-(1|2|3|4|5|6|7|9|25)\/400\/400$/.exec(url);
  return match ? "/demo-product-" + match[1] + ".webp" : url;
}

export const departmentPhotos: Record<string, string> = {
  electronics: "/demo-product-6.webp", fashion: "/demo-product-9.webp", "home-living": "/desk-lamp.webp",
  beauty: "/department-beauty.webp", sports: "/department-sports.webp", toys: "/department-toys.webp",
  books: "/coastline-journal.webp", grocery: "/department-grocery.webp",
};
