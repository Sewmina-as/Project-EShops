// Substitute the seeded demo placeholder URLs with curated studio photography.
// Vendor uploads keep their own imageUrl untouched.
const SEEDED_PRODUCT_PHOTOS: Record<string, string> = {
  "1": "/demo-product-1.webp",
  "2": "/demo-product-2.webp",
  "3": "/demo-product-3.webp",
  "4": "/demo-product-4.webp",
  "5": "/demo-product-5.webp",
  "6": "/demo-product-6.webp",
  "7": "/demo-product-7.webp",
  "8": "https://images.unsplash.com/photo-1517668808822-9ebb02f2a0e6?auto=format&fit=crop&w=800&q=80",
  "9": "/demo-product-9.webp",
  "10": "https://images.unsplash.com/photo-1593784991095-a205069470b6?auto=format&fit=crop&w=800&q=80",
  "11": "https://images.unsplash.com/photo-1505740420928-5e560c06d30e?auto=format&fit=crop&w=800&q=80",
  "12": "https://images.unsplash.com/photo-1489987707025-afc232f7ea0f?auto=format&fit=crop&w=800&q=80",
  "13": "https://images.unsplash.com/photo-1524805444758-089113d48a6d?auto=format&fit=crop&w=800&q=80",
  "14": "https://images.unsplash.com/photo-1556911220-e15b29be8c8f?auto=format&fit=crop&w=800&q=80",
  "15": "/desk-lamp.webp",
  "16": "https://images.unsplash.com/photo-1583847268964-b28dc8f51f92?auto=format&fit=crop&w=800&q=80",
  "17": "/department-beauty.webp",
  "18": "/department-beauty.webp",
  "19": "/department-beauty.webp",
  "20": "/department-sports.webp",
  "21": "https://images.unsplash.com/photo-1576678927484-cc907957088c?auto=format&fit=crop&w=800&q=80",
  "22": "/department-sports.webp",
  "23": "/department-toys.webp",
  "24": "/department-toys.webp",
  "25": "/demo-product-25.webp",
  "26": "/field-notebook.webp",
  "27": "/department-grocery.webp",
  "28": "/department-grocery.webp",
  "29": "/desk-set.webp",
  "30": "https://images.unsplash.com/photo-1517336714731-489689fd1ca8?auto=format&fit=crop&w=800&q=80",
};

export function productPhoto(url: string) {
  const match = /^https:\/\/picsum\.photos\/seed\/shopkart-(\d+)\/400\/400$/.exec(url);
  if (match && SEEDED_PRODUCT_PHOTOS[match[1]]) {
    return SEEDED_PRODUCT_PHOTOS[match[1]];
  }
  return url;
}

export const departmentPhotos: Record<string, string> = {
  electronics: "/demo-product-6.webp",
  fashion: "/demo-product-9.webp",
  "home-living": "/desk-lamp.webp",
  beauty: "/department-beauty.webp",
  sports: "/department-sports.webp",
  toys: "/department-toys.webp",
  books: "/coastline-journal.webp",
  grocery: "/department-grocery.webp",
};
