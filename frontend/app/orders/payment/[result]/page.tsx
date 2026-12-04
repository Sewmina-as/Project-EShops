"use client";
import {useEffect,useState} from "react";
import Link from "next/link";
import {Frame} from "../../../components/workspace";
export default function Page(){const [id,set]=useState("");useEffect(()=>{Promise.resolve(sessionStorage.getItem("kadevia.lastPayment")||"").then(set);},[]);
return <Frame title="Payment status"><p>Your order shows the latest status received from the payment gateway. A notification may take a moment to arrive.</p><Link className="primary" href={id?"/orders/"+id:"/orders"}>View my order</Link></Frame>}
