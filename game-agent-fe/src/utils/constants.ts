export interface Game{id:number;name:string;shortName:string;description:string;icon:string;category:string}
export const AVAILABLE_GAMES:Game[]=[{id:1,name:'CS2',shortName:'CS2',description:'经典团队竞技FPS',icon:'🎯',category:'FPS'},{id:2,name:'PUBG',shortName:'PUBG',description:'大逃杀百人求生',icon:'🏝️',category:'大逃杀'},{id:3,name:'原神',shortName:'原神',description:'开放世界冒险RPG',icon:'🌟',category:'RPG'},{id:4,name:'王者荣耀',shortName:'王者',description:'5v5 MOBA竞技',icon:'⚔️',category:'MOBA'}]
export function getGameNameById(id:number):string{const g=AVAILABLE_GAMES.find(g=>g.id===id);return g?.name||'未知'}
