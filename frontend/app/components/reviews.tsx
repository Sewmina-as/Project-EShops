"use client";
import {useState,useEffect} from "react";
import {useAuth} from "../context/auth-context";
import {request} from "../lib/api";
import {shop,message} from "../lib/commerce";
import {useAction,Pager} from "./workspace";
import type {PageResponse} from "../types";
interface Review{id:string;authorName:string;rating:number;title:string;comment:string}
export default function Reviews({id}:{id:string}){
 const {user}=useAuth();const [page,setPage]=useState(0);const [revision,refresh]=useState(0);
 const [result,set]=useState<PageResponse<Review>>();const [loadError,setError]=useState("");const {act,busy,error}=useAction();
 useEffect(()=>{let active=true;request<PageResponse<Review>>("/products/"+id+"/reviews?page="+page,{cache:"no-store"}).then(r=>{if(active){set(r);setError("");}}).catch(e=>{if(active)setError(message(e));});return()=>{active=false;};},[id,page,revision]);
 return <section><h2>Customer reviews</h2>{loadError?<p role="alert">{loadError}</p>:result?.items.length?result.items.map(r=><article className="panel" key={r.id}><b>{r.authorName} · {r.rating}/5</b><h3>{r.title}</h3><p>{r.comment}</p></article>):<p>{result?"No reviews yet.":"Loading reviews…"}</p>}<Pager page={page} set={setPage} next={result?.hasNext}/>{user&&<form className="panel fields" onSubmit={e=>{e.preventDefault();const form=e.currentTarget;const f=new FormData(form);void act(async()=>{await shop("/products/"+id+"/reviews","POST",{rating:Number(f.get("rating")),comment:f.get("comment")});form.reset();refresh(x=>x+1);});}}><h3>Review your delivered purchase</h3><label>Rating<select name="rating">{[5,4,3,2,1].map(n=><option key={n}>{n}</option>)}</select></label><label>Your review<textarea required name="comment" maxLength={2000}/></label><button disabled={busy}>Publish review</button>{error&&<p role="alert">{error}</p>}</form>}</section>
}
