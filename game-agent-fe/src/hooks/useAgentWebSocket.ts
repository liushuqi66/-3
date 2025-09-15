import{useRef,useCallback,useState}from'react';
export interface StreamCallbacks{onStart?:(id:string)=>void;onChunk?:(c:string)=>void;onComplete?:(d:any)=>void;onError?:(e:string)=>void}
type ConnectionStatus='idle'|'connecting'|'connected'|'error'|'closed';
export function useAgentWebSocket(){
  const ws=useRef<WebSocket|null>(null);const cbs=useRef<StreamCallbacks>({});const[connected,setConnected]=useState(false);const[status,setStatus]=useState<ConnectionStatus>('idle');
  const connect=useCallback(()=>{const t=localStorage.getItem('accessToken');if(!t)return;if(ws.current?.readyState===WebSocket.CONNECTING||ws.current?.readyState===WebSocket.OPEN)return;
    setStatus('connecting');const dev=import.meta.env.DEV;const p=window.location.protocol==='https:'?'wss:':'ws:';const h=window.location.host;
    const url=dev?`${p}//${h}/ws/agent?token=${encodeURIComponent(t)}`:`${import.meta.env.VITE_WS_URL||`${p}//${h}`}/ws/agent?token=${encodeURIComponent(t)}`;
    const s=new WebSocket(url);ws.current=s;
    s.onopen=()=>{setConnected(true);setStatus('connected')};
    s.onmessage=(e)=>{try{const m=JSON.parse(e.data);switch(m.type){case'start':cbs.current.onStart?.(m.responseId);break;case'chunk':cbs.current.onChunk?.(m.content);break;case'complete':cbs.current.onComplete?.(m.data);break;case'error':cbs.current.onError?.(m.message);break}}catch(e){}};
    s.onclose=()=>{setConnected(false);ws.current=null;};
    s.onerror=()=>{setStatus('error')};
  },[]);
  const disconnect=useCallback(()=>{ws.current?.close(1000);ws.current=null;setConnected(false);setStatus('closed')},[]);
  const send=useCallback((cid:number,msg:string,callbacks:StreamCallbacks)=>{cbs.current=callbacks;const d=()=>ws.current?.send(JSON.stringify({action:'stream',conversationId:cid,message:msg}));
    if(!ws.current||ws.current.readyState!==WebSocket.OPEN){connect();const iv=setInterval(()=>{if(ws.current?.readyState===WebSocket.OPEN){clearInterval(iv);d()}},100);setTimeout(()=>{clearInterval(iv);if(ws.current?.readyState!==WebSocket.OPEN)callbacks.onError?.('连接超时')},5000);return}d()
  },[connect]);
  return{connect,disconnect,sendStream:send,isConnected:connected,status};
}
