import{create}from'zustand';import{persist}from'zustand/middleware';
interface User{id:number;username:string;email:string;nickname?:string;avatar?:string;role:number}
interface AuthState{user:User|null;accessToken:string|null;refreshToken:string|null;isAuthenticated:boolean;setAuth:(u:User,at:string,rt:string)=>void;logout:()=>void}
export const useAuthStore=create<AuthState>()(persist((set)=>({user:null,accessToken:null,refreshToken:null,isAuthenticated:false,
  setAuth:(u,at,rt)=>{localStorage.setItem('accessToken',at);localStorage.setItem('refreshToken',rt);set({user:u,accessToken:at,refreshToken:rt,isAuthenticated:true})},
  logout:()=>{localStorage.removeItem('accessToken');localStorage.removeItem('refreshToken');set({user:null,accessToken:null,refreshToken:null,isAuthenticated:false})}
}),{name:'auth-storage'}));
