import { useEffect, useState, type FormEvent } from 'react'
import { api, message } from './api'
import { Availability } from './availability'

type Dentist = { id: string; name: string; active: boolean }

export function Dentists({ admin, timeZone }: { admin: boolean; timeZone: string }) {
  const [selected, setSelected] = useState<Dentist | null>(null)
  const [rows, setRows] = useState<Dentist[] | null>(null)
  const [confirmId, setConfirmId] = useState<string | null>(null)
  const [pending, setPending] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  async function refresh() {
    setError('')
    try { setRows(await api<Dentist[]>('/dentists')) }
    catch (e) { setRows(null); setError(message(e)) }
  }

  useEffect(() => { void refresh() }, [])

  async function register(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = event.currentTarget
    setPending(true); setNotice(''); setError('')
    try {
      await api('/dentists', 'POST', { name: new FormData(form).get('name') })
      form.reset(); setNotice('Odontólogo registrado.'); await refresh()
    } catch (e) { setError(message(e)) } finally { setPending(false) }
  }

  async function deactivate(dentist: Dentist) {
    setPending(true); setNotice(''); setError('')
    try {
      await api('/dentists/' + dentist.id + '/inactive', 'PUT')
      setConfirmId(null); setNotice('Se dio de baja a ' + dentist.name + '.'); await refresh()
    } catch (e) { setError(message(e)) } finally { setPending(false) }
  }

  if (selected) return <Availability key={selected.id} dentist={selected.id} name={selected.name} admin={admin}
    timeZone={timeZone} close={() => { setSelected(null); void refresh() }}/>

  return <><div className="section-head"><div><p className="eyebrow">Directorio</p><h1>Odontólogos</h1></div></div>
    {error && <div role="alert">{error} <button onClick={refresh}>Actualizar directorio</button></div>}
    <p className="success" role="status">{notice}</p>
    <div className="dentist-layout"><section className="sheet"><h2>{admin ? 'Profesionales del consultorio' : 'Profesionales activos'}</h2>
      {rows === null ? !error && <p className="empty">Cargando directorio…</p>
        : rows.length === 0 ? <p className="empty">{admin ? 'Aún no hay odontólogos registrados.' : 'No hay odontólogos activos.'}</p>
        : <ul>{rows.map(d => <li className="dentist-row" key={d.id}>
          <div><b>{d.name}</b>{admin && <small>{d.active ? 'Activo' : 'Inactivo'}</small>}</div>
          {d.active && <button onClick={() => setSelected(d)}>Ver horarios</button>}
          {admin && d.active && (confirmId === d.id ? <div className="confirm">
            <p>¿Dar de baja a {d.name}? Dejará de aparecer en el directorio de recepción.</p>
            <div className="actions"><button disabled={pending} onClick={() => deactivate(d)}>Confirmar baja</button>
            <button disabled={pending} onClick={() => setConfirmId(null)}>Cancelar</button></div>
          </div> : <button disabled={pending} className="link" aria-label={'Dar de baja a ' + d.name}
            onClick={() => setConfirmId(d.id)}>Dar de baja</button>)}
        </li>)}</ul>}
    </section>
    {admin && <section className="sheet"><h2>Registrar odontólogo</h2><form onSubmit={register}>
      <label>Nombre del odontólogo<input name="name" required maxLength={120}/></label>
      <button className="primary" disabled={pending}>Registrar odontólogo</button></form></section>}</div></>
}
