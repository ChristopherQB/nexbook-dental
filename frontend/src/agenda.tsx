import { useEffect, useState, type FormEvent } from 'react'
import { api, ApiError, message, type Directory, type Patient } from './api'

type Visit = { id: string; startsAt: string; endsAt: string; patientName: string; dentistName: string; cancelled: boolean }
type Professional = { id: string; name: string; active: boolean }
type Window = { weekday: number; startsAt: string; endsAt: string }

function Booking({ date, close, saved }: { date: string; close: () => void; saved: () => void }) {
  const [dentists, setDentists] = useState<Professional[]>([])
  const [dentist, setDentist] = useState('')
  const [query, setQuery] = useState('')
  const [patients, setPatients] = useState<Patient[]>([])
  const [patient, setPatient] = useState('')
  const [windows, setWindows] = useState<Window[] | null>(null)
  const [error, setError] = useState('')
  const [pending, setPending] = useState(false)
  useEffect(() => {
    api<Professional[]>('/dentists').then(rows => setDentists(rows.filter(d => d.active))).catch(e => setError(message(e)))
  }, [])
  useEffect(() => {
    let current = true
    api<Directory>('/patients?q=' + encodeURIComponent(query)).then(data => { if (current) setPatients(data.items) })
      .catch(e => { if (current) setError(message(e)) })
    return () => { current = false }
  }, [query])
  useEffect(() => {
    let current = true
    if (dentist) api<Window[]>('/dentists/' + dentist + '/availability').then(rows => {
      const weekday = new Date(date + 'T12:00:00Z').getUTCDay() || 7
      if (current) setWindows(rows.filter(w => w.weekday === weekday))
    }).catch(e => { if (current) setError(message(e)) })
    return () => { current = false }
  }, [dentist, date])
  async function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault(); setError('')
    const data = new FormData(e.currentTarget)
    const startsAt = String(data.get('start')), endsAt = String(data.get('end'))
    if (!windows?.some(w => w.startsAt <= startsAt && endsAt <= w.endsAt && startsAt < endsAt)) {
      setError('Selecciona un intervalo completo dentro del horario de atención.'); return
    }
    setPending(true)
    try {
      await api('/appointments', 'POST', {date, dentistId: dentist, patientId: patient, startsAt, endsAt})
      saved()
    } catch (ex) {
      if (ex instanceof ApiError && ex.status === 409) setError('Horario sin disponibilidad. Revisa las citas del paciente y del odontólogo.')
      else setError(message(ex))
    } finally { setPending(false) }
  }
  return <section className="sheet"><h2>Reservar cita</h2><form onSubmit={submit}>
    <label>Buscar paciente<input type="search" value={query} maxLength={120} onChange={e => {
      setQuery(e.target.value); setPatient(''); setPatients([])
    }}/></label>
    <label>Paciente<select required value={patient} onChange={e => setPatient(e.target.value)}>
      <option value="">Selecciona un paciente</option>{patients.map(p => <option key={p.id} value={p.id}>{p.name}{p.phone ? ' · ' + p.phone : ''}</option>)}
    </select></label>
    <label>Odontólogo<select required value={dentist} onChange={e => {setWindows(null); setDentist(e.target.value)}}>
      <option value="">Selecciona un odontólogo</option>{dentists.map(d => <option key={d.id} value={d.id}>{d.name}</option>)}
    </select></label>
    {dentist && <small role="status">{windows === null ? 'Cargando horarios…' : windows.length
      ? 'Horario de atención · ' + windows.map(w => w.startsAt + '–' + w.endsAt).join(', ')
      : 'Sin horario de atención para este día.'}</small>}
    <div className="actions"><label>Inicio de cita<input required type="time" name="start"/></label>
      <label>Fin de cita<input required type="time" name="end"/></label></div>
    {error && <p role="alert">{error}</p>}
    <div className="actions"><button className="primary" disabled={pending || !windows?.length}>Guardar cita</button>
      <button type="button" disabled={pending} onClick={close}>Volver</button></div>
  </form></section>
}

function Day({ date }: { date: string }) {
  const [rows, setRows] = useState<Visit[] | null>(null)
  const [booking, setBooking] = useState(false)
  const [confirm, setConfirm] = useState<string | null>(null)
  const [pending, setPending] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  async function refresh() {
    setError('')
    try { setRows(await api<Visit[]>('/appointments?date=' + date)) }
    catch (e) { setRows(null); setError(message(e)) }
  }
  useEffect(() => { void refresh() }, [date])
  async function cancel(id: string) {
    setError(''); setPending(true)
    try { await api('/appointments/' + id + '/cancelled', 'PUT'); setConfirm(null); setNotice('Cita cancelada.'); await refresh() }
    catch (e) { setError(message(e)) } finally { setPending(false) }
  }
  if (booking) return <Booking date={date} close={() => setBooking(false)} saved={() => {
    setBooking(false); setNotice('Cita reservada.'); void refresh()
  }}/>
  return <section className="sheet"><div className="toolbar"><h2>Citas programadas {rows && <span className="count">{rows.filter(v => !v.cancelled).length}</span>}</h2>
    <button className="primary" onClick={() => setBooking(true)}>＋ Reservar cita</button></div>
    <p role="status">{notice}</p>{error && <div role="alert">{error} <button onClick={refresh}>Reintentar</button></div>}
    {rows === null ? !error && <p className="empty">Cargando agenda…</p> : !rows.length ? <p className="empty">Sin citas para esta fecha.</p>
      : <ul>{rows.map(v => <li className="dentist-row" key={v.id}><div><b>{v.startsAt}–{v.endsAt} · {v.patientName}</b>
        <small>{v.dentistName} · {v.cancelled ? 'Cancelada' : 'Programada'}</small></div>
        {!v.cancelled && (confirm === v.id ? <div className="actions"><button disabled={pending} onClick={() => cancel(v.id)}>Confirmar cancelación</button>
          <button disabled={pending} onClick={() => setConfirm(null)}>Conservar cita</button></div>
          : <button onClick={() => setConfirm(v.id)}>Cancelar cita</button>)}</li>)}</ul>}
  </section>
}

export function Agenda({ timeZone }: { timeZone: string }) {
  const today = new Intl.DateTimeFormat('sv-SE', {timeZone, year:'numeric', month:'2-digit', day:'2-digit'}).format(new Date())
  const [date, setDate] = useState(today)
  return <><div className="section-head"><div><p className="eyebrow">{timeZone}</p><h1>Agenda diaria</h1></div>
    <label>Fecha de la agenda<input type="date" value={date} onChange={e => setDate(e.target.value)}/></label></div>
    {date && <Day key={date} date={date}/>}</>
}
