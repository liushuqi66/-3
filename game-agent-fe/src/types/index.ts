export interface User{id:number;username:string;email:string;nickname?:string;avatar?:string;role:number;status:number;createdAt:string}
export interface ConversationDTO{id:number;gameId:number;gameName:string;title:string;messageCount:number;createdAt:string;updatedAt:string}
export interface ChatMessage{id:number;role:number;content:string;createdAt:string}
export interface DashboardStats{conversationCount:number;knowledgeCount:number;aiResponseCount:number}
export interface ApiResponse<T>{code:number;message:string;data:T}
export enum UserRole{USER=1,VIP=2,ADMIN=3}
export type ConnectionStatus='idle'|'connecting'|'connected'|'error'|'closed'
export interface StreamCallbacks{onStart?:(id:string)=>void;onChunk?:(c:string)=>void;onComplete?:(d:any)=>void;onError?:(e:string)=>void}
