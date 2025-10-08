import{useRef,useCallback,useState}from'react';
export interface StreamCallbacks{onStart?:(id:string)=>void;onChunk?:(c:string)=>void;onComplete?:(d:any)=>void;onError?:(e:string)=>void}
type ConnectionStatus='idle'|'connecting'|'connected'|'error'|'closed';
const WS_TIMEOUT=5000;
export function useAgentWebSocket(){
  const ws=useRef<WebSocket|null>(null);const cbs=useRef<StreamCallbacks>({});const[connected,setConnected]=useState(false);const[status,setStatus]=useState<ConnectionStatus>('idle');const hbTimer=useRef<any>(null);
  const clearTimers=useCallback(()=>{if(hbTimer.current){clearInterval(hbTimer.current);hbTimer.current=null}},[ ]);
  const connect=useCallback(()=>{const t=localStorage.getItem('accessToken');if(!t){setStatus('error');return};if(ws.current?.readyState===WebSocket.CONNECTING||ws.current?.readyState===WebSocket.OPEN)return;
    clearTimers();setStatus('connecting');const p=window.location.protocol==='https:'?'wss:':'ws:';const h=window.location.host;
    const url=`${p}//${h}/ws/agent?token=${encodeURIComponent(t)}`;
    const s=new WebSocket(url);ws.current=s;
    s.onopen=()=>{setConnected(true);setStatus('connected');hbTimer.current=setInterval(()=>{if(s.readyState===WebSocket.OPEN)s.send(JSON.stringify({action:'ping'}))},30000)};
    s.onmessage=(e)=>{try{const m=JSON.parse(e.data);switch(m.type){case'start':cbs.current.onStart?.(m.responseId);break;case'chunk':cbs.current.onChunk?.(m.content);break;case'complete':cbs.current.onComplete?.(m.data);break;case'error':cbs.current.onError?.(m.message);break}}catch(e){}};
    s.onclose=(e)=>{setConnected(false);ws.current=null;clearTimers();if(e.code!==1000){setTimeout(connect,3000)}};
    s.onerror=()=>{setStatus('error')};
  },[clearTimers]);
  const disconnect=useCallback(()=>{clearTimers();ws.current?.close(1000,'主动断开');ws.current=null;setConnected(false);setStatus('closed')},[clearTimers]);
  const send=useCallback((cid:number,msg:string,cbs2:StreamCallbacks)=>{cbs.current=cbs2;const d=()=>ws.current?.send(JSON.stringify({action:'stream',conversationId:cid,message:msg}));
    if(!ws.current||ws.current.readyState!==WebSocket.OPEN){connect();let to:any,iv:any;
      iv=setInterval(()=>{if(ws.current?.readyState===WebSocket.OPEN){clearInterval(iv);clearTimeout(to);d()}},100);
      to=setTimeout(()=>{clearInterval(iv);if(ws.current?.readyState!==WebSocket.OPEN)cbs2.onError?.('连接超时,请重试')},WS_TIMEOUT);
      return}d()
  },[connect]);
  return{connect,disconnect,sendStream:send,isConnected:connected,status};
}
