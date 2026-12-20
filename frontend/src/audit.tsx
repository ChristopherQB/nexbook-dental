import {useEffect,useState} from 'react'
import {api,message} from './api'

type Event={id:number;actor:string;method:string;route:string;status:number;recordedAt:string}
type History={items:Event[];nextBefore:number|null}

export function Audit({timeZone}:{timeZone:string}) {
  const [history,setHistory]=useState<History|null>(null)
  const [before,setBefore]=useState<number[]>([])
  const [error,setError]=useState('')
  const [retry,setRetry]=useState(0)
  const cursor=before.at(-1)
  useEffect(()=>{
    let current=true
    setError('');setHistory(null)
    api<History>(cursor?'/audit?before='+cursor:'/audit')
      .then(data=>{if(current)setHistory(data)})
      .catch(e=>{if(current)setError(message(e))})
    return ()=>{current=false}
  },[cursor,retry])
  return <><div className="section-head"><h1>Auditoría</h1></div><section className="sheet">
    {error?<p role="alert">{error} <button onClick={()=>setRetry(r=>r+1)}>Reintentar</button></p>:
      !history?<p role="status">Cargando actividad…</p>:!history.items.length?<p>Sin operaciones registradas.</p>:
        <ul>{history.items.map(e=><li className="member" key={e.id}><b>{e.actor}</b>
          <span>{e.method} {e.route} · HTTP {e.status}</span>
          <small>{new Date(e.recordedAt).toLocaleString('es-MX',{timeZone})}</small></li>)}</ul>}
    <div className="pager">
      {before.length>0 && <button onClick={()=>setBefore(b=>b.slice(0,-1))}>Más recientes</button>}
      {history?.nextBefore!=null && <button onClick={()=>setBefore([...before,history.nextBefore!])}>Más antiguas</button>}
    </div></section></>
}
