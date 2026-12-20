import { useEffect, useState, type FormEvent } from 'react'
import { api, message, type Directory, type Patient } from './api'
import { Odontogram } from './odontogram'
import { Treatments } from './treatments'

type History = { notes: {id: string; author: string; recordedAt: string; body: string}[]; hasNext: boolean }

function Chart({ patient, timeZone, close }: { patient: Patient; timeZone: string; close: () => void }) {
  const [page, setPage] = useState(0)
  const [revision, setRevision] = useState(0)
  const [history, setHistory] = useState<History | null>(null)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [busy, setBusy] = useState(false)
  const [showTeeth, setShowTeeth] = useState(false)
  const [plans, setPlans] = useState(false)
  const path = '/clinical/patients/' + patient.id + '/notes'
  useEffect(() => {
    let current = true
    setHistory(null); setError('')
    api<History>(path + '?page=' + page).then(h => { if (current) setHistory(h) })
      .catch(e => { if (current) setError(message(e)) })
    return () => { current = false }
  }, [path, page, revision])
  async function append(e: FormEvent<HTMLFormElement>) {
    e.preventDefault(); setBusy(true); setError(''); setNotice('')
    const form = e.currentTarget
    try {
      await api(path, 'POST', {body: new FormData(form).get('body')})
      form.reset(); setPage(0); setRevision(n => n + 1); setNotice('Nota incorporada al expediente.')
    } catch (ex) { setError(message(ex)) } finally { setBusy(false) }
  }
  return <><button className="link" onClick={close}>← Volver a expedientes</button>
    <div className="section-head"><div><p className="eyebrow">Expediente clínico</p><h1>{patient.name}</h1></div></div>
    <div className="actions mb-4"><button aria-pressed={!showTeeth && !plans} onClick={() => {setPlans(false);setShowTeeth(false)}}>Notas clínicas</button>
      <button aria-pressed={showTeeth} onClick={() => {setPlans(false);setShowTeeth(true)}}>Odontograma</button>
      <button aria-pressed={plans} onClick={()=>{setPlans(true);setShowTeeth(false)}}>Planes de tratamiento</button></div>
    {plans && <Treatments patientId={patient.id}/>}
    {showTeeth && <Odontogram patientId={patient.id} timeZone={timeZone}/>}
    <div hidden={showTeeth || plans}><div className="dentist-layout"><section className="sheet"><h2>Historial de notas</h2>
    {error && <p role="alert">{error}</p>}
    {history === null ? !error && <p>Cargando historial…</p> : !history.notes.length ? <p className="empty">Expediente sin notas.</p>
      : <ol>{history.notes.map(n => <li key={n.id} className="member"><b>{n.author}</b>
        <small>{new Date(n.recordedAt).toLocaleString('es-MX',{timeZone})}</small><p className="whitespace-pre-wrap">{n.body}</p></li>)}</ol>}
    <div className="pager">{page > 0 && <button onClick={() => setPage(p => p-1)}>Más recientes</button>}
      {history?.hasNext && <button onClick={() => setPage(p => p+1)}>Más antiguas</button>}</div></section>
    <section className="sheet"><h2>Agregar nota</h2><form onSubmit={append}>
      <label>Nota clínica<textarea name="body" required maxLength={4000} rows={6}/></label>
      <small>Usa datos ficticios. Podrás añadir aclaraciones como nuevas notas.</small>
      <button className="primary" disabled={busy}>Guardar nota</button><p role="status">{notice}</p>
    </form></section></div></div></>
}

export function Records({ timeZone }: { timeZone: string }) {
  const [selected, setSelected] = useState<Patient | null>(null)
  const [query, setQuery] = useState('')
  const [page, setPage] = useState(0)
  const [data, setData] = useState<Directory | null>(null)
  const [error, setError] = useState('')
  useEffect(() => {
    let current = true
    setData(null); setError('')
    api<Directory>('/patients?' + new URLSearchParams({q: query, page: String(page)}))
      .then(d => { if (current) setData(d) }).catch(e => { if (current) setError(message(e)) })
    return () => { current = false }
  }, [query,page])
  if (selected) return <Chart patient={selected} timeZone={timeZone} close={() => setSelected(null)}/>
  return <><div className="section-head"><h1>Expedientes</h1></div><section className="sheet">
    <div className="toolbar"><h2>Pacientes del consultorio</h2><input type="search" placeholder="Buscar por nombre…"
      aria-label="Buscar expediente" value={query} maxLength={120} onChange={e => {setQuery(e.target.value);setPage(0)}}/></div>
    {error && <p role="alert">{error}</p>}{data?.items.map(p => <div key={p.id} className="dentist-row">
      <b>{p.name}</b><button onClick={() => setSelected(p)}>Abrir expediente</button></div>)}
    {data && !data.items.length && <p className="empty">Sin pacientes en esta búsqueda.</p>}
    {data && data.pages > 1 && <div className="pager"><button disabled={!page} onClick={() => setPage(p=>p-1)}>Anterior</button>
      <span>{page+1} de {data.pages}</span><button disabled={page+1>=data.pages} onClick={() => setPage(p=>p+1)}>Siguiente</button></div>}</section></>
}
