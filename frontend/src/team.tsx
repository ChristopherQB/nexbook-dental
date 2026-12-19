import { useEffect, useState, type FormEvent } from 'react'
import { api, message, roleName, type Member } from './api'

export function Team() {
  const [members, setMembers] = useState<Member[] | null>(null)
  const [dentists, setDentists] = useState<{id: string; name: string; active: boolean}[]>([])
  const [professional, setProfessional] = useState(false)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [notice, setNotice] = useState('')
  async function load() {
    setError('')
    try {
      const [team, professionals] = await Promise.all([api<Member[]>('/members'), api<typeof dentists>('/dentists')])
      setMembers(team); setDentists(professionals.filter(d => d.active && !team.some(m => m.dentistId === d.id)))
    } catch (e) { setError(message(e)) }
  }
  useEffect(() => { void load() }, [])
  async function add(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = event.currentTarget
    const data = new FormData(form)
    setBusy(true); setError(''); setNotice('')
    try {
      const path = professional ? '/dentists/' + data.get('dentist') + '/account' : '/members'
      await api(path, 'POST', {email: data.get('email'), password: data.get('password')})
      form.reset(); setNotice(professional ? 'Cuenta de odontología creada.' : 'Cuenta de recepción creada.'); await load()
    } catch (e) { setError(message(e)) } finally { setBusy(false) }
  }
  return <><div className="section-head"><div><p className="eyebrow">Administración</p><h1>Equipo</h1></div></div>
    {error && <div role="alert">{error} <button onClick={load}>Actualizar</button></div>}
    <p role="status" className="success">{notice}</p>
    <div className="team-grid"><section className="sheet"><h2>Miembros del consultorio</h2>
      {members?.map(m => <div className="member" key={m.email}><b>{m.email}</b><small>{roleName[m.role]}</small></div>)}</section>
      <section className="sheet"><h2>Agregar cuenta</h2><form onSubmit={add}>
        <label>Rol de la cuenta<select value={professional ? 'DENTIST' : 'RECEPTION'} onChange={e => setProfessional(e.target.value === 'DENTIST')}>
          <option value="RECEPTION">Recepción</option><option value="DENTIST">Odontología</option></select></label>
        {professional && <label>Ficha profesional<select name="dentist" required defaultValue="">
          <option value="">Selecciona una ficha sin cuenta</option>{dentists.map(d => <option key={d.id} value={d.id}>{d.name}</option>)}</select></label>}
        <label>Correo electrónico<input name="email" type="email" maxLength={254} required/></label>
        <label>Contraseña inicial<input type="password" name="password" minLength={12} maxLength={128} autoComplete="new-password" required/></label>
        <small>Usa al menos 12 caracteres.</small><button className="primary" disabled={busy}>Crear cuenta</button>
      </form></section></div></>
}
