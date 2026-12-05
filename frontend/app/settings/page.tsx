"use client";
import Link from "next/link";
import {Frame,useAction} from "../components/workspace";
import {useAuth} from "../context/auth-context";
import {shop} from "../lib/commerce";
export default function Page(){const {user,logout}=useAuth();const {busy,act,error}=useAction();return <Frame title="Account settings"><div className="panel"><span className="account-badge">Signed in</span><h2>{user?.fullName}</h2><p>{user?.email}</p><div className="actions"><Link className="primary" href="/seller">Seller workspace</Link>{user?.roles.includes("ADMIN")&&<Link className="primary" href="/admin">Administration</Link>}<button className="secondary" disabled={busy} onClick={()=>act(logout)}>Sign out</button></div></div>
 <form className="panel fields" onSubmit={e=>{e.preventDefault();const f=new FormData(e.currentTarget);void act(async()=>{await shop("/users/me/password","POST",{currentPassword:f.get("old"),newPassword:f.get("new")});await logout();});}}><h2>Change password</h2><label>Current password<input required autoComplete="current-password" name="old" type="password"/></label><label>New password<input required minLength={12} autoComplete="new-password" name="new" type="password"/></label><button disabled={busy}>Update and sign out</button></form>{error&&<p role="alert">{error}</p>}</Frame>}
