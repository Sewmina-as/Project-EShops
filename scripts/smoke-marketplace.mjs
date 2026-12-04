// Run only against a disposable seeded demo. This creates two orders and advances one shipment.
import assert from "node:assert/strict";

const origin = new URL(process.env.KADEVIA_SMOKE_ORIGIN || "http://localhost:3000").origin;
if (!["localhost", "127.0.0.1"].includes(new URL(origin).hostname)) throw Error("Use a local demo instance.");
function browser() {
  const cookies = new Map();
  return async (path, method="GET", data, key) => {
    const headers = {Origin:origin, Cookie:[...cookies].map(([k,v])=>k+"="+v).join("; ")};
    if(data) headers["Content-Type"]="application/json";
    if(key) headers["Idempotency-Key"]=key;
    const response=await fetch(origin+"/api/shop"+path,{method,headers,body:data?JSON.stringify(data):undefined});
    for(const cookie of response.headers.getSetCookie()){
      const pair=cookie.split(";")[0];const i=pair.indexOf("=");cookies.set(pair.slice(0,i),pair.slice(i+1));
      if(pair.startsWith("kadevia_"))assert.match(cookie,/HttpOnly/i);
    }
    const body=await response.text();
    if(!response.ok)throw Error(method+" "+path+" "+response.status+" "+body.slice(0,300));
    return body?JSON.parse(body):null;
  };
}
const buyer=browser(),seller=browser(),admin=browser();
const email="qa-"+crypto.randomUUID()+"@example.test",password="Demo-Password-947!";
await buyer("/auth/register","POST",{fullName:"Marketplace QA",email,password});
assert.deepEqual(await buyer("/auth/login","POST",{email,password}),{signedIn:true});
assert.equal((await buyer("/users/me")).email,email);
const getProduct=async name=>(await buyer("/products?q="+encodeURIComponent(name))).items.find(p=>p.name===name);
const lamp=await getProduct("Arc Desk Lamp"),journal=await getProduct("Coastline Journal");
assert.ok(lamp&&journal);assert.notEqual(lamp.soldBy,journal.soldBy);
const merge={items:[{productId:lamp.id,quantity:1},{productId:journal.id,quantity:1}],keepHighestQuantity:true};
await buyer("/cart/merge","POST",merge);assert.equal((await buyer("/cart/merge","POST",merge)).itemCount,2);
const shippingAddress={fullName:"Marketplace QA",phone:"0771234567",line1:"1 Test Lane",city:"Kelaniya",country:"LK"};
const key=crypto.randomUUID(),payload={shippingAddress,paymentMethod:"CASH_ON_DELIVERY"};
const order=await buyer("/orders","POST",payload,key);
assert.equal((await buyer("/orders","POST",payload,key)).id,order.id);
assert.equal(order.shipments.length,2);assert.equal((await buyer("/cart")).itemCount,0);
await seller("/auth/login","POST",{email:"vendor@shopkart.local",password:"ChangeMe!12345"});
const mine=await seller("/vendor/orders/"+order.id);
assert.deepEqual(mine.items.map(i=>i.productId),[lamp.id]);
await seller("/vendor/orders/"+order.id+"/shipments/"+mine.shipmentId+"/status","PUT",{status:"PROCESSING"});
const updated=await buyer("/orders/"+order.id);
assert.deepEqual(updated.shipments.map(s=>s.status).sort(),["CONFIRMED","PROCESSING"]);
await buyer("/cart/items","POST",{productId:journal.id,quantity:1});
const online=await buyer("/orders","POST",{shippingAddress,paymentMethod:"ONLINE"},crypto.randomUUID());
const form=await buyer("/payments/orders/"+online.id+"/checkout","POST");
assert.equal(form.checkoutUrl,"https://sandbox.payhere.lk/pay/checkout");
assert.ok(form.fields.hash);assert.equal(form.fields.merchant_id,"1200000","Use fake merchant for simulation.");
await buyer("/dev/payments/orders/"+online.id+"/simulate?result=SUCCESS","POST");
assert.equal((await buyer("/orders/"+online.id)).status,"CONFIRMED");
await admin("/auth/login","POST",{email:"admin@shopkart.local",password:"ChangeMe!12345"});
assert.ok((await admin("/admin/payments")).items.some(p=>p.orderId===online.id&&p.status==="SUCCESS"));
await assert.rejects(()=>buyer("/admin/payments"),/403/);
const cross=await fetch(origin+"/api/shop/cart/items",{method:"POST",headers:{Origin:"https://wrong.example"}});
assert.equal(cross.status,403);
console.log("PASS: cookie login, replay-safe guest merge, split COD checkout, seller isolation, payment simulation, admin access, origin check");
console.log("PERSISTENCE_ORDER="+order.id);
