import { request } from "./api";
export interface Line { productId:number; name:string; quantity:number; unitPrice:number; issue?:string }
export interface Cart { items:Line[]; itemCount:number; subtotal:number; shippingFee:number; total:number; currency:string; hasIssues:boolean }
export interface Shipment { id:string; soldBy:string; status:string; trackingNumber?:string; items:Line[] }
export interface Order { id:string; orderNumber:string; status:string; total:number; currency:string; paymentMethod:string; shipments:Shipment[] }
export interface VendorOrder { shippingAddress:{fullName:string;phone:string;line1:string;line2?:string;city:string;district?:string;postalCode?:string}; orderId:string; shipmentId:string; trackingNumber?:string; orderNumber:string; status:string; subtotal:number; items:Line[] }
export interface Store { id:string; name:string; status:string; description:string }
export const money = (n:number) => new Intl.NumberFormat("en-LK",{style:"currency",currency:"LKR"}).format(n);
export function shop<T>(path:string, method="GET", data?:unknown, key?:string) {
  return request<T>(path,{method,cache:"no-store",headers:key?{"Idempotency-Key":key}:undefined,body:data===undefined?undefined:JSON.stringify(data)},true);
}
export function message(error:unknown) { return error instanceof Error ? error.message : "Please try again."; }
