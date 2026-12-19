import { useEffect, useState, type FormEvent } from 'react'
import { api, message, type Member } from './api'

export function Team() {
  const [members, setMembers] = useState<Member[] | null>(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [notice, setNotice] = useState('')
  async function load() {
    setError('')
    try { setMembers(await api<Member[]>('/members')) } catch (e) { setError(message(e)) }
  }
  useEffect(() => { void load() }, [])
  async function add(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = event.currentTarget
    const data = new FormData(form)
    setBusy(true); setError(''); setNotice('')
    try {
      await api('/members', 'POST', {email: data.get('email'), password: data.get('password')})
      form.reset(); setNotice('Cuenta de recepción creada.'); await load()
    } catch (e) { setError(message(e)) } finally { setBusy(false) }
  }
  return <><div className="section-head"><div><p className="eyebrow">Administración</p><h1>Equipo</h1></div></div>
    {error && <div role="alert">{error} <button onClick={load}>Actualizar</button></div>}
    <p role="status" className="success">{notice}</p>
    <div className="team-grid"><section className="sheet"><h2>Miembros del consultorio</h2>
      {members?.map(m => <div className="member" key={m.email}><b>{m.email}</b><small>{m.role === 'ADMIN' ? 'Administración' : 'Recepción'}</small></div>)}</section>
      <section className="sheet"><h2>Agregar recepción</h2><form onSubmit={add}>
        <label>Correo electrónico<input name="email" type="email" maxLength={254} required/></label>
        <label>Contraseña inicial<input type="password" name="password" minLength={12} maxLength={128} autoComplete="new-password" required/></label>
        <small>Usa al menos 12 caracteres.</small><button className="primary" disabled={busy}>Crear cuenta</button>
      </form></section></div></>
}
