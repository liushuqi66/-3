import axios from'axios';export type{ApiResponse,User,ConversationDTO,ChatMessage,DashboardStats}from'../types';
const B=import.meta.env.VITE_API_BASE_URL||'http://localhost:8080/api';
const c=axios.create({baseURL:B,timeout:30000,headers:{'Content-Type':'application/json'}});
c.interceptors.request.use((cfg)=>{const t=localStorage.getItem('accessToken');if(t)cfg.headers.Authorization=`Bearer ${t}`;return cfg});
c.interceptors.response.use((r)=>r.data,async(e)=>{
  const o=e.config;if(e.response?.status===401&&!o._retry){o._retry=true;const rt=localStorage.getItem('refreshToken');if(rt){try{const r=await axios.post(`${B}/auth/refresh`,{refreshToken:rt});const{accessToken,refreshToken:nrt}=r.data.data;localStorage.setItem('accessToken',accessToken);localStorage.setItem('refreshToken',nrt);o.headers.Authorization=`Bearer ${accessToken}`;return c(o)}catch{localStorage.removeItem('accessToken');localStorage.removeItem('refreshToken');window.location.href='/login'}}}
  return Promise.reject(e)});
export default c;
export const authAPI={login:(d:any)=>c.post('/auth/login',d),register:(d:any)=>c.post('/auth/register',d)};
export const conversationAPI={create:(d:any)=>c.post('/conversation',d),list:(p?:any)=>c.get('/conversation',{params:p}),getDetail:(id:number)=>c.get(`/conversation/${id}`),getHistory:(id:number,pg=0,sz=20)=>c.get(`/conversation/${id}/history`,{params:{page:pg,size:sz}})};
export const userAPI={getProfile:()=>c.get('/user/profile')};
export const dashboardAPI={getStats:()=>c.get('/dashboard/stats')};
