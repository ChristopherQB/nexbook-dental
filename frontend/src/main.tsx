import { useEffect, useState, type FormEvent } from 'react'
import { createRoot } from 'react-dom/client'
import { api, ApiError, message, roleName, type Session } from './api'
import { Records } from './records'
import { Catalog } from './catalog'
import { Treatments } from './treatments'
import { Operations } from './operations'
import { Audit } from './audit'
import { Patients } from './patients'
import { Team } from './team'
import { Dentists } from './dentists'
import { Agenda } from './agenda'
import './style.css'

function Brand() {
  return <div className="brand"><span className="mark" aria-hidden="true">✳</span><span>nexbook<span className="brand-sub">DENTAL</span></span></div>
}

function Access({ onLogin }: { onLogin: (session: Session) => void }) {
  const [register, setRegister] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setBusy(true); setError('')
    const data = new FormData(event.currentTarget)
    const email = String(data.get('email')).trim()
    const password = String(data.get('password'))
    try {
      if (register) {
        await api('/clinics', 'POST', { clinicName: data.get('clinic'), credentials: { email, password } })
        setRegister(false)
      }
      await api('/login', 'POST', new URLSearchParams({ email, password }))
      onLogin(await api<Session>('/session'))
    } catch (e) { setError(message(e)) } finally { setBusy(false) }
  }
  return <main className="access">
    <section className="cover"><Brand/><div className="seal" aria-hidden="true"><i/><i/><i/><i/></div>
      <div className="cover-footer"><span>Gestión de consultorios</span><span>✳</span></div></section>
    <section className="access-form"><div className="access-inner">
      <p className="eyebrow">Acceso al consultorio</p><h1>{register ? 'Crea tu consultorio' : 'Inicia sesión'}</h1>
      <form onSubmit={submit}>
        {register && <label>Nombre del consultorio<input name="clinic" maxLength={120} required autoComplete="organization"/></label>}
        <label>Correo electrónico<input name="email" type="email" maxLength={254} required autoComplete="username"/></label>
        <label>Contraseña<input name="password" type="password" minLength={register ? 12 : 1} maxLength={128} required autoComplete={register ? 'new-password' : 'current-password'}/></label>
        {register && <small>Usa al menos 12 caracteres.</small>}
        {error && <p role="alert">{error}</p>}
        <button className="primary" disabled={busy}>{busy ? 'Procesando…' : register ? 'Crear consultorio' : 'Entrar al consultorio'} <span aria-hidden="true">→</span></button>
      </form><button disabled={busy} className="link" onClick={() => {setRegister(!register); setError('')}}>{register ? 'Ya tengo una cuenta' : 'Registrar un consultorio'}</button>
    </div></section></main>
}

function App() {
  const [session, setSession] = useState<Session | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [area, setArea] = useState<'agenda' | 'patients' | 'team' | 'dentists' | 'catalog' | 'budgets' | 'operations' | 'audit'>('agenda')
  function reset() { setSession(null); setArea('agenda'); setError('') }
  async function load() {
    setLoading(true); setError('')
    try { setSession(await api<Session>('/session')) }
    catch (e) { if (!(e instanceof ApiError && [401,403].includes(e.status))) setError(message(e)) }
    finally { setLoading(false) }
  }
  useEffect(() => {
    void load()
    window.addEventListener('session-ended', reset)
    return () => window.removeEventListener('session-ended', reset)
  }, [])
  if (loading) return <main className="notice">Abriendo consultorio…</main>
  if (!session && error) return <main className="notice"><p role="alert">{error}</p><button onClick={load}>Reintentar</button></main>
  if (!session) return <Access onLogin={setSession}/>
  const clinical = session.role === 'DENTIST'
  return <div className="workspace"><aside><Brand/><nav aria-label="Consultorio">
    {clinical ? <button aria-current={area !== 'catalog' ? 'page' : undefined} onClick={() => setArea('agenda')}>Expedientes clínicos</button> : <>
    <button aria-current={area === 'agenda' ? 'page' : undefined} onClick={() => setArea('agenda')}>Agenda diaria</button>
    <button aria-current={area === 'patients' ? 'page' : undefined} onClick={() => setArea('patients')}>Directorio de pacientes</button>
    <button aria-current={area === 'dentists' ? 'page' : undefined} onClick={() => setArea('dentists')}>Odontólogos</button>
    <button aria-current={area === 'budgets' ? 'page' : undefined} onClick={() => setArea('budgets')}>Presupuestos y cobros</button>
    <button aria-current={area === 'operations' ? 'page' : undefined} onClick={() => setArea('operations')}>Operación del consultorio</button>
    {session.role === 'ADMIN' && <button aria-current={area === 'team' ? 'page' : undefined} onClick={() => setArea('team')}>Equipo del consultorio</button>}
    {session.role === 'ADMIN' && <button aria-current={area === 'audit' ? 'page' : undefined} onClick={() => setArea('audit')}>Auditoría</button>}
    </>}
    <button aria-current={area === 'catalog' ? 'page' : undefined} onClick={() => setArea('catalog')}>Servicios dentales</button>
    </nav><div className="account"><small>{session.email}</small><button onClick={async () => {
      try { await api('/logout', 'POST'); reset() } catch (e) { setError(message(e)) }
    }}>Cerrar sesión</button></div></aside>
    <main className="content"><header className="topline"><b>{session.clinicName}</b><span>{roleName[session.role]}</span></header>
      {error && <p role="alert">{error}</p>}
      {area === 'catalog' ? <Catalog admin={session.role === 'ADMIN'}/> : clinical ? <Records timeZone={session.timeZone}/> : <>{area === 'agenda' && <Agenda timeZone={session.timeZone}/>}
      {area === 'patients' && <Patients/>}
      {area === 'budgets' && <Treatments/>}
      {area === 'operations' && <Operations admin={session.role==='ADMIN'}/>}
      {area === 'audit' && <Audit timeZone={session.timeZone}/>}
      {area === 'dentists' && <Dentists admin={session.role === 'ADMIN'} timeZone={session.timeZone}/>}
      {area === 'team' && <Team/>}</>}</main></div>
}
createRoot(document.getElementById('root')!).render(<App/>)
