import {useEffect,useState,type FormEvent} from 'react'
import {api,ApiError,message} from './api'

type Material={id:string;name:string;stock:number}
type Order={id:string;supplier:string;description:string;stage:'REQUESTED'|'RECEIVED'|'DELIVERED'}
type Totals={budgets:number;total:number;paid:number;balance:number}
type Movement={reference:string;delta:number;reason:string;actor:string}
const labels={REQUESTED:'Solicitado',RECEIVED:'Recibido',DELIVERED:'Entregado'}
const pesos=new Intl.NumberFormat('es-MX',{style:'currency',currency:'MXN'})

export function Operations({admin}:{admin:boolean}) {
  const [stock,setStock]=useState<Material[]>([])
  const [orders,setOrders]=useState<Order[]>([])
  const [report,setReport]=useState<Totals|null>(null)
  const [history,setHistory]=useState<Movement[]|null>(null)
  const [selected,setSelected]=useState('')
  const [ref,setRef]=useState(()=>crypto.randomUUID())
  const [error,setError]=useState('')
  const [busy,setBusy]=useState(false)
  async function load(){
    const [m,o,r]=await Promise.all([api<Material[]>('/materials'),api<Order[]>('/lab-orders'),admin?api<Totals>('/reports/financial'):null])
    setStock(m);setOrders(o);setReport(r)
  }
  useEffect(()=>{load().catch(e=>setError(message(e)))},[admin])
  async function act(action:()=>Promise<void>){
    setBusy(true);setError('')
    try{await action();await load()}catch(e){setError(e instanceof ApiError && e.status===409?'Conflicto de existencias o estado. Revisa los datos.':message(e))}
    finally{setBusy(false)}
  }
  function submit(e:FormEvent<HTMLFormElement>,action:(data:FormData)=>Promise<void>){
    e.preventDefault()
    const form=e.currentTarget
    void act(async()=>{await action(new FormData(form));form.reset()})
  }
  return <><div className="section-head"><h1>Operación del consultorio</h1></div>{error && <p role="alert">{error}</p>}
    {report && <section className="sheet"><h2>Reporte financiero acumulado</h2><p>{report.budgets} presupuestos emitidos · Total {pesos.format(report.total)} · Cobrado {pesos.format(report.paid)} · Pendiente {pesos.format(report.balance)}</p></section>}
    <section className="sheet"><h2>Avisos pendientes</h2>
    {!stock.some(m=>!m.stock) && !orders.some(o=>o.stage==='RECEIVED') && <p>Sin avisos pendientes.</p>}
    {stock.filter(m=>!m.stock).map(m=><p key={m.id}>Material agotado · {m.name}</p>)}
    {orders.filter(o=>o.stage==='RECEIVED').map(o=><p key={o.id}>Pendiente de entrega · {o.supplier} · {o.description}</p>)}</section>
    <div className="dentist-layout"><section className="sheet"><h2>Inventario</h2>
    {admin && <form onSubmit={e=>submit(e,async d=>{await api('/materials','POST',{name:d.get('name')})})}>
      <label>Nombre del material<input name="name" required maxLength={120}/></label><button disabled={busy}>Agregar material</button></form>}
    {stock.map(m=><div className="dentist-row" key={m.id}><b>{m.name} · {m.stock} unidades</b>
      <button disabled={busy} onClick={()=>void act(async()=>{setSelected(m.id);setHistory(await api<Movement[]>('/materials/'+m.id+'/movements'))})}>Ver movimientos</button></div>)}
    {selected && <><h3>Movimientos de {stock.find(m=>m.id===selected)?.name}</h3>
    {history?.map(m=><p key={m.reference}>{m.delta>0?'+':''}{m.delta} · {m.reason} · {m.actor}</p>)}
    {admin && <form onSubmit={e=>submit(e,async d=>{
      await api('/materials/'+selected+'/movements/'+ref,'PUT',{delta:Number(d.get('delta')),reason:d.get('reason')})
      setRef(crypto.randomUUID());setHistory(await api<Movement[]>('/materials/'+selected+'/movements'))
    })}><label>Unidades (negativo para salida)<input type="number" required step="1" name="delta" min="-1000000" max="1000000"/></label>
      <label>Motivo<input required maxLength={200} name="reason"/></label><button disabled={busy}>Registrar movimiento</button></form>}</>}</section>
    <section className="sheet"><h2>Pedidos a laboratorios</h2><form onSubmit={e=>submit(e,async d=>{
      await api('/lab-orders','POST',{supplier:d.get('supplier'),description:d.get('description')})
    })}><label>Laboratorio<input required name="supplier" maxLength={120}/></label>
      <label>Descripción del pedido<input required maxLength={200} name="description"/></label><button disabled={busy}>Solicitar pedido</button></form>
    {orders.map(o=><div className="member" key={o.id}><b>{o.supplier} · {o.description}</b><small>{labels[o.stage]}</small>
      {o.stage!=='DELIVERED' && <button disabled={busy} onClick={()=>void act(async()=>{await api('/lab-orders/'+o.id+'/stage','PUT',
        {stage:o.stage==='REQUESTED'?'RECEIVED':'DELIVERED'})})}>{o.stage==='REQUESTED'?'Marcar recibido':'Marcar entregado'}</button>}</div>)}</section></div></>
}
