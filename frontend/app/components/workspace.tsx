"use client";
import {useCallback,useEffect,useState} from "react";
import Link from "next/link";
import Header from "./header";
import Footer from "./footer";
import {useAuth} from "../context/auth-context";
import {message,shop} from "../lib/commerce";
export function Frame({title,children,privatePage=true,role}:{title:string;children:React.ReactNode;privatePage?:boolean;role?:string}){
 const {user,isLoading}=useAuth();return <><Header/><main className="market work"><h1>{title}</h1>{privatePage&&isLoading?<p>Loading account…</p>:privatePage&&!user?<Link className="primary" href="/login">Sign in to continue</Link>:role&&!user?.roles.includes(role)?<p>This page requires the {role.toLowerCase()} role.</p>:children}</main><Footer/></>
}
export function useResource<T>(path:string|null){
 const {user}=useAuth();const [revision,setRevision]=useState(0);
 const key=user?.id+"|"+path+"|"+revision;
 const [result,set]=useState<{key:string;value?:T;error?:string}>();
 useEffect(()=>{let live=true;if(path&&user)shop<T>(path).then(value=>{if(live)set({key,value});}).catch(e=>{if(live)set({key,error:message(e)});});return()=>{live=false;};},[path,user,key]);
 return {data:result?.key===key?result.value:undefined,error:result?.key===key?result.error:undefined,reload:useCallback(()=>setRevision(n=>n+1),[])};
}
export function Feedback({error,retry}:{error?:string;retry?:()=>void}){return <p role="status">{error||"Loading…"} {error&&retry&&<button onClick={retry}>Retry</button>}</p>}
export function useAction(){
 const [busy,setBusy]=useState(false);const [error,setError]=useState("");
 async function act(fn:()=>Promise<void>){setBusy(true);setError("");try{await fn();}catch(e){setError(message(e));}finally{setBusy(false);}}
 return {busy,error,act};
}
export function Pager({page,next,set}:{page:number;next?:boolean;set:(n:number)=>void}){return <div className="actions">{page>0&&<button onClick={()=>set(page-1)}>Previous</button>}{next&&<button onClick={()=>set(page+1)}>Next</button>}</div>}
