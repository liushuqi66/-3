import{useState,useRef,useEffect}from'react';import{Card,Input,Button,Space,Avatar,Select}from'antd';import{SendOutlined,UserOutlined,RobotOutlined}from'@ant-design/icons';import{useAgentWebSocket}from'../hooks/useAgentWebSocket';import{AVAILABLE_GAMES}from'../utils/constants';
export default function Chat(){const[msgs,setMsgs]=useState<{role:string;content:string}[]>([]);const[input,setInput]=useState('');const[loading,setLoading]=useState(false);const[gameId,setGameId]=useState(1);const{connect,sendStream,disconnect,isConnected}=useAgentWebSocket();const bot=useRef<HTMLDivElement>(null);
  useEffect(()=>{connect();return()=>disconnect()},[]);
  useEffect(()=>{bot.current?.scrollIntoView({behavior:'smooth'})},[msgs]);
  const handleSend=()=>{if(!input.trim())return;const msg=input.trim();setMsgs(p=>[...p,{role:'user',content:msg},{role:'assistant',content:''}]);setInput('');setLoading(true);
    const idx=msgs.length+1;sendStream(1,msg,{onChunk:(c)=>{setMsgs(p=>{const n=[...p];if(n[idx])n[idx]={...n[idx],content:n[idx].content+c};return n})},onComplete:()=>{setLoading(false)},onError:(e)=>{setMsgs(p=>{const n=[...p];n[idx]={...n[idx],content:'错误:'+e};return n});setLoading(false)}});
  };
  return<div className="flex flex-col h-[calc(100vh-120px)]"><Card className="mb-2"><Select value={gameId} onChange={setGameId} style={{width:140}} options={AVAILABLE_GAMES.map(g=>({value:g.id,label:g.name}))}/></Card>
    <div className="flex-1 overflow-auto bg-white rounded p-4 mb-2"><Space direction="vertical" className="w-full">{msgs.map((m,i)=><div key={i} className={`flex ${m.role==='user'?'justify-end':'justify-start'} mb-2`}><div className={`p-3 rounded max-w-[70%] ${m.role==='user'?'bg-blue-500 text-white':'bg-gray-100'}`}>{m.content||(m.role==='assistant'&&loading?'思考中...':'')}</div></div>)}<div ref={bot}/></Space></div>
    <div className="flex gap-2"><Input.TextArea value={input} onChange={e=>setInput(e.target.value)} onPressEnter={e=>{e.preventDefault();handleSend()}} placeholder="输入游戏相关问题..." autoSize={{minRows:1,maxRows:4}}/><Button type="primary" icon={<SendOutlined/>} onClick={handleSend} loading={loading}>发送</Button></div></div>
}
