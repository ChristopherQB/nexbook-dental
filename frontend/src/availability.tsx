import { useEffect, useState, type FormEvent } from 'react'
import { api, ApiError, message } from './api'

const days = ['Lunes', 'Martes', 'Miércoles', 'Jueves', 'Viernes', 'Sábado', 'Domingo']
type Interval = { id: string; weekday: number; startsAt: string; endsAt: string }

export function Availability({ dentist, name, timeZone, admin, close }: {
  dentist: string; name: string; timeZone: string; admin: boolean; close: () => void
}) {
  const path = '/dentists/' + dentist + '/availability'
  const [slots, setSlots] = useState<Interval[] | null>(null)
  const [error, setError] = useState('')
  const [pending, setPending] = useState(false)
  const [notice, setNotice] = useState('')
  useEffect(() => {
    let current = true
    api<Interval[]>(path).then(data => { if (current) setSlots(data) })
      .catch(e => { if (current) setError(message(e)) })
    return () => { current = false }
  }, [path])

  async function add(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const fields = new FormData(event.currentTarget)
    const startsAt = String(fields.get('startsAt')), endsAt = String(fields.get('endsAt'))
    setError(''); setNotice('')
    if (startsAt >= endsAt) { setError('El fin debe ser posterior al inicio.'); return }
    setPending(true)
    try {
      await api(path, 'POST', {weekday: Number(fields.get('weekday')), startsAt, endsAt})
      setSlots(await api<Interval[]>(path)); setNotice('Horario guardado.')
    } catch (e) {
      setError(e instanceof ApiError && e.status === 409 ? 'Este horario se cruza con otro del mismo día.' : message(e))
    } finally { setPending(false) }
  }

  async function remove(id: string) {
    setPending(true); setError(''); setNotice('')
    try {
      await api(path + '/' + id, 'DELETE')
      setSlots(await api<Interval[]>(path)); setNotice('Horario retirado.')
    } catch (e) { setError(message(e)) } finally { setPending(false) }
  }

  return <section className="sheet"><button className="link" onClick={close}>← Volver al directorio</button>
    <h2>Horario semanal de {name}</h2><p className="my-3">Zona horaria del consultorio · {timeZone}</p>
    {error && <p role="alert">{error}</p>}<p role="status">{notice}</p>
    {slots === null ? !error && <p>Cargando horario…</p> : !slots.length ? <p className="empty">Sin horarios registrados.</p>
      : <ul>{slots.map(s => <li key={s.id} className="dentist-row"><span><b>{days[s.weekday - 1]}</b> · {s.startsAt}–{s.endsAt}</span>
        {admin && <button disabled={pending} aria-label={'Retirar ' + days[s.weekday - 1] + ' ' + s.startsAt} onClick={() => remove(s.id)}>Retirar</button>}</li>)}</ul>}
    {admin && <form onSubmit={add}><label>Día de la semana<select name="weekday">{days.map((day,i) =>
      <option key={day} value={i+1}>{day}</option>)}</select></label>
      <div className="actions"><label>Hora de inicio<input type="time" required name="startsAt"/></label>
      <label>Hora de fin<input type="time" required name="endsAt"/></label></div>
      <button className="primary" disabled={pending}>Agregar horario</button></form>}</section>
}
