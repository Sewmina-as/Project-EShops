import { notFound } from "next/navigation";
import NewsletterAction from "./newsletter-action";

export const metadata = { referrer: "no-referrer" as const, robots: { index: false } };

export default async function NewsletterPage({ params }: { params: Promise<{ action: string }> }) {
  const { action } = await params;
  if (action !== "confirm" && action !== "unsubscribe") notFound();
  return <NewsletterAction action={action} />;
}
