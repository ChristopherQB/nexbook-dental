import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { api, ApiError, message } from './api'

const findings = {
  NO_FINDING: ['Sin hallazgo', '○'],
  OBSERVATION: ['Observación', '●'],
  RESTORATION: ['Restauración', '◆'],
  ABSENT: ['Ausente', '×']
} as const
type Finding = keyof typeof findings
type Observation = {tooth: string; revision: number; finding: Finding; detail: string; author: string; recordedAt: string}
type History = {items: Observation[]; hasNext: boolean}
const quadrants = ['Superior derecha', 'Superior izquierda', 'Inferior derecha', 'Inferior izquierda']

function ToothHistory({ tooth, path, timeZone, onChange }: {
  tooth: string; path: string; timeZone: string; onChange: (entry: Observation) => void
}) {
  const [history, setHistory] = useState<History | null>(null)
  const [revision, setRevision] = useState<number | null>(null)
  const [page, setPage] = useState(0)
  const [refresh, setRefresh] = useState(0)
  const [finding, setFinding] = useState<Finding | ''>('')
  const [detail, setDetail] = useState('')
  const [conflict, setConflict] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  useEffect(() => {
    let active = true
    api<History>(path + '?page=' + page).then(data => {
      if (!active) return
      setHistory(data)
      if (page === 0) {
        setRevision(data.items[0]?.revision ?? 0)
        if (data.items[0]) onChange(data.items[0])
      }
    }).catch(e => { if (active) setError(message(e)) })
    return () => { active = false }
  }, [path, page, refresh, onChange])
  function loadLatest() {
    setConflict(false); setRevision(null); setHistory(null); setError(''); setPage(0); setRefresh(r => r + 1)
  }
  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (revision === null || !finding) return
    setBusy(true); setError(''); setNotice('')
    try {
      await api(path, 'POST', {finding, detail, previousRevision: revision})
      setFinding(''); setDetail(''); setNotice('Observación guardada.'); loadLatest()
    } catch (ex) {
      if (ex instanceof ApiError && ex.status === 409) {
        setConflict(true); setError('Otro profesional actualizó la pieza. Revisa el historial antes de volver a guardar.')
      } else setError(message(ex))
    } finally { setBusy(false) }
  }
  return <div className="dentist-layout mt-4"><section className="sheet"><h2>Pieza {tooth}</h2>
    <form onSubmit={save}><label>Estado observado<select required value={finding} onChange={e => setFinding(e.target.value as Finding)}>
      <option value="">Selecciona un estado</option>{Object.entries(findings).map(([key,[label]]) => <option key={key} value={key}>{label}</option>)}
    </select></label><label>Detalle (opcional)<textarea rows={3} maxLength={1000} value={detail} onChange={e => setDetail(e.target.value)}/></label>
    {error && <p role="alert">{error} <button type="button" onClick={loadLatest}>Revisar historial</button></p>}
    <button disabled={busy || conflict || revision === null} className="primary">Guardar observación</button><p role="status">{notice}</p></form></section>
    <section className="sheet"><h2>Historial de la pieza {tooth}</h2>
    {history === null ? <p>Cargando historial…</p> : !history.items.length ? <p className="empty">Sin registros para esta pieza.</p> :
      <ol>{history.items.map(o => <li key={o.revision} className="member"><b>{findings[o.finding][0]}</b>
        <small>{o.author} · {new Date(o.recordedAt).toLocaleString('es-MX',{timeZone})}</small>
        {o.detail && <p className="whitespace-pre-wrap">{o.detail}</p>}</li>)}</ol>}
    <div className="pager">{page > 0 && <button onClick={() => { setHistory(null); setPage(p => p-1) }}>Más recientes</button>}
      {history?.hasNext && <button onClick={() => { setHistory(null); setPage(p => p+1) }}>Más antiguas</button>}</div></section></div>
}

export function Odontogram({ patientId, timeZone }: {patientId: string; timeZone: string}) {
  const path = '/clinical/patients/' + patientId + '/odontogram'
  const [temporary, setTemporary] = useState(false)
  const [selected, setSelected] = useState<string | null>(null)
  const [current, setCurrent] = useState<Record<string, Observation>>({})
  const [ready, setReady] = useState(false)
  const [error, setError] = useState('')
  const [retry, setRetry] = useState(0)
  const update = useCallback((entry: Observation) => setCurrent(previous => ({...previous, [entry.tooth]: entry})), [])
  useEffect(() => {
    let active = true
    setError(''); setReady(false)
    api<Observation[]>(path).then(rows => {
      if (active) { setCurrent(Object.fromEntries(rows.map(o => [o.tooth,o]))); setReady(true) }
    }).catch(e => { if (active) setError(message(e)) })
    return () => { active = false }
  }, [path,retry])
  const order = temporary ? [5,6,8,7] : [1,2,4,3]
  return <><section className="sheet"><div className="toolbar"><h2>Odontograma</h2><label>Dentición<select value={temporary ? 'temporal' : 'permanente'}
    onChange={e => {setTemporary(e.target.value === 'temporal');setSelected(null)}}><option value="permanente">Permanente</option><option value="temporal">Temporal</option></select></label></div>
    {error ? <p role="alert">{error} <button onClick={() => setRetry(n=>n+1)}>Reintentar</button></p> : !ready ? <p>Cargando odontograma…</p> :
    <><div className="tooth-map">{order.map((q,i) => {
      const count = temporary ? 5 : 8
      return <fieldset key={q}><legend>{quadrants[i]} del paciente</legend><div className="tooth-row">{Array.from({length:count},(_,j) => {
        const tooth = String(q) + (i % 2 === 0 ? count-j : j+1)
        const entry = current[tooth]
        return <button key={tooth} className="tooth" data-state={entry?.finding} aria-pressed={selected === tooth}
          aria-label={'Pieza ' + tooth + ', ' + (entry ? findings[entry.finding][0] : 'Sin registro')} onClick={() => setSelected(tooth)}>
          <b>{tooth}</b><span aria-hidden="true">{entry ? findings[entry.finding][1] : '–'}</span></button>
      })}</div></fieldset>
    })}</div><p className="tooth-key">– Sin registro · ○ Sin hallazgo · ● Observación · ◆ Restauración · × Ausente</p></>}
    </section>{selected && <ToothHistory key={selected} tooth={selected} path={path+'/'+selected} timeZone={timeZone} onChange={update}/>}</>
}
