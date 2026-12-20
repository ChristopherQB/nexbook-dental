import {useEffect, useState, type FormEvent} from 'react'
import {api, ApiError, message} from './api'

type Plan = {id:string; title:string; patientName:string; quoted:boolean; total:number; paid:number; balance:number}
type Service = {id:string; name:string; version:number; priceMxn:number}
type Detail = {summary:Plan; lines:{name:string; unitPrice:number; quantity:number}[];
  payments:{reference:string; amount:number; paidAt:string}[]}
const pesos = new Intl.NumberFormat('es-MX',{style:'currency',currency:'MXN'})

function NewPlan({path, close}: {path:string; close:()=>void}) {
  const [catalog,setCatalog] = useState<Service[]>([])
  const [quantities,setQuantities] = useState<Record<string,string>>({})
  const [error,setError] = useState('')
  const [busy,setBusy] = useState(false)
  async function load() {
    try {setCatalog(await api<Service[]>('/services'))} catch(e){setError(message(e))}
  }
  useEffect(()=>{void load()},[])
  async function submit(event:FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const title=new FormData(event.currentTarget).get('title')
    const lines=catalog.filter(s=>Number(quantities[s.id])>0).map(s=>({serviceId:s.id,version:s.version,quantity:Number(quantities[s.id])}))
    if (!lines.length){setError('Selecciona al menos un servicio indicando la cantidad.');return}
    setBusy(true);setError('')
    try {await api(path,'POST',{title,lines});close()} catch(e){
      if(e instanceof ApiError && e.status===409){await load();setError('Cambió el catálogo. Revisa los servicios y precios antes de guardar.')}
      else setError(message(e))
    } finally {setBusy(false)}
  }
  return <section className="sheet"><h2>Nuevo plan de tratamiento</h2><form onSubmit={submit}>
    <label>Nombre del plan<input name="title" required maxLength={120}/></label>
    {!catalog.length && <p>El consultorio necesita servicios activos para crear un plan.</p>}
    {catalog.map(s=><label key={s.id}>{s.name} · {pesos.format(s.priceMxn)} · Cantidad
      <input type="number" min="0" max="999" step="1" placeholder="0" value={quantities[s.id]??''}
        onChange={e=>setQuantities({...quantities,[s.id]:e.target.value})}/></label>)}
    {error && <p role="alert">{error}</p>}<div className="actions"><button className="primary" disabled={busy}>Guardar plan</button>
      <button type="button" disabled={busy} onClick={close}>Volver</button></div></form></section>
}

function PlanDetail({path,clinical,close}:{path:string;clinical:boolean;close:()=>void}) {
  const [data,setData]=useState<Detail|null>(null)
  const [busy,setBusy]=useState(false)
  const [error,setError]=useState('')
  const [reference,setReference]=useState(()=>crypto.randomUUID())
  async function load() {
    try {setData(await api<Detail>(path))} catch(e){setError(message(e))}
  }
  useEffect(()=>{void load()},[path])
  async function issue() {
    setBusy(true);setError('')
    try {await api(path+'/issued','PUT');await load()}catch(e){setError(message(e))} finally {setBusy(false)}
  }
  async function pay(e:FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const form=e.currentTarget
    setBusy(true);setError('')
    try {
      await api(path+'/payments/'+reference,'PUT',{amount:new FormData(form).get('amount')})
      setReference(crypto.randomUUID()); form.reset(); await load()
    } catch(ex){setError(ex instanceof ApiError && ex.status===409 ? 'Revisa el saldo y la referencia del abono.' : message(ex));await load()}
    finally {setBusy(false)}
  }
  return <section className="sheet"><button className="link" onClick={close}>← Volver al listado</button>
    {error && <p role="alert">{error}</p>}{data && <><p className="eyebrow">{data.summary.quoted?'Presupuesto emitido':'Plan de tratamiento'}</p>
    <h2>{data.summary.title}</h2><p>{data.summary.patientName}</p>
    <ul>{data.lines.map((line,i)=><li key={i} className="dentist-row"><b>{line.name}</b>
      <span>{line.quantity} × {pesos.format(line.unitPrice)}</span></li>)}</ul>
    <div className="member"><b>Total {pesos.format(data.summary.total)} MXN</b>
      <span>Abonado {pesos.format(data.summary.paid)} · Saldo {pesos.format(data.summary.balance)}</span></div>
    {data.payments.map(p=><div className="member" key={p.reference}><b>Abono {pesos.format(p.amount)}</b>
      <small>{new Date(p.paidAt).toLocaleDateString('es-MX')} · {p.reference}</small></div>)}
    {!clinical && (!data.summary.quoted ? <button disabled={busy} onClick={issue}>Emitir presupuesto</button> :
      <>{data.summary.balance>0 && <form onSubmit={pay}><label>Importe del abono en MXN<input type="number" name="amount" min="0.01" step="0.01" max={data.summary.balance} required/></label>
      <button className="primary" disabled={busy}>Registrar abono</button></form>}<button onClick={()=>window.print()}>Imprimir o guardar PDF</button></>)}</>}</section>
}

export function Treatments({patientId}:{patientId?:string}) {
  const path=patientId ? '/clinical/patients/'+patientId+'/plans' : '/budgets'
  const [rows,setRows]=useState<Plan[]>([])
  const [mode,setMode]=useState<string|null>(null)
  const [error,setError]=useState('')
  const [loaded,setLoaded]=useState(false)
  useEffect(()=>{
    if(mode) return
    let current=true
    setLoaded(false);setError('')
    api<Plan[]>(path).then(r=>{if(current){setRows(r);setLoaded(true)}}).catch(e=>{if(current)setError(message(e))})
    return ()=>{current=false}
  },[path,mode])
  if(mode==='new') return <NewPlan path={path} close={()=>setMode(null)}/>
  if(mode) return <PlanDetail path={path+'/'+mode} clinical={!!patientId} close={()=>setMode(null)}/>
  return <section className="sheet"><div className="toolbar"><h2>{patientId?'Planes de tratamiento':'Presupuestos y cobros'}</h2>
    {patientId && <button onClick={()=>setMode('new')}>Nuevo plan</button>}</div>{error && <p role="alert">{error}</p>}
    {loaded && !rows.length && <p className="empty">Aún no hay planes registrados.</p>}
    {rows.map(p=><div className="dentist-row" key={p.id}><div><b>{p.title}</b><small>{p.patientName} · {p.quoted?'Emitido':'Por emitir'} · {pesos.format(p.total)}</small></div>
      <button onClick={()=>setMode(p.id)}>Ver detalle</button></div>)}</section>
}
