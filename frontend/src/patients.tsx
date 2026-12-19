import { useEffect, useState, type FormEvent } from 'react'
import { api, message, type Directory, type Patient } from './api'

function PatientForm({ patient, onDone, onClose }: {
  patient: Patient | null; onDone: () => void; onClose: () => void
}) {
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); setBusy(true); setError('')
    const data = new FormData(event.currentTarget)
    try {
      await api(patient ? '/patients/' + patient.id : '/patients', patient ? 'PUT' : 'POST', {
        name: data.get('name'), phone: data.get('phone'), version: patient?.version
      })
      onDone()
    } catch (e) { setError(message(e)) } finally { setBusy(false) }
  }
  return <section className="sheet"><h2>{patient ? 'Editar paciente' : 'Registrar paciente'}</h2>
    <form onSubmit={save}>
      <label>Nombre completo<input name="name" required maxLength={120} defaultValue={patient?.name} autoFocus/></label>
      <label>Teléfono (opcional)<input type="tel" name="phone" maxLength={25} defaultValue={patient?.phone}/></label>
      {error && <p role="alert">{error}</p>}
      <div className="actions"><button className="primary" disabled={busy}>Guardar paciente</button>
      <button type="button" onClick={onClose} disabled={busy}>Cancelar</button></div>
    </form></section>
}

export function Patients() {
  const [query, setQuery] = useState('')
  const [page, setPage] = useState(0)
  const [refresh, setRefresh] = useState(0)
  const [data, setData] = useState<Directory | null>(null)
  const [error, setError] = useState('')
  const [edit, setEdit] = useState<Patient | 'new' | null>(null)
  const [notice, setNotice] = useState('')
  useEffect(() => {
    let current = true
    setData(null); setError('')
    api<Directory>('/patients?' + new URLSearchParams({q: query, page: String(page)}))
      .then(value => { if (current) setData(value) })
      .catch(e => { if (current) setError(message(e)) })
    return () => { current = false }
  }, [query, page, refresh])
  function done() {
    setNotice(edit === 'new' ? 'Paciente registrado.' : 'Ficha actualizada.')
    setEdit(null); setQuery(''); setPage(0); setRefresh(r => r + 1)
  }
  return <><div className="section-head"><div><p className="eyebrow">Directorio</p><h1>Pacientes</h1></div>
    {!edit && <button className="primary" onClick={() => { setEdit('new'); setNotice('') }}>＋ Registrar paciente</button>}</div>
    {edit ? <PatientForm patient={edit === 'new' ? null : edit} onDone={done} onClose={() => {setEdit(null); setRefresh(r => r + 1)}}/> : <>
    <p role="status" className="success">{notice}</p>
    <section className="sheet"><div className="toolbar"><h2>{query ? 'Coincidencias' : 'Pacientes registrados'} {data && <span className="count">{data.total}</span>}</h2>
      <input aria-label="Buscar paciente por nombre" type="search" placeholder="Buscar por nombre…" value={query} maxLength={120}
        onChange={e => { setQuery(e.target.value); setPage(0) }}/></div>
      {error ? <div className="empty"><p role="alert">{error}</p><button onClick={() => setRefresh(r => r+1)}>Reintentar</button></div>
        : !data ? <p className="empty" role="status">Cargando pacientes…</p>
        : !data.items.length ? <p className="empty">{query ? 'Sin coincidencias para esta búsqueda.' : 'El primer paciente que registres aparecerá aquí.'}</p>
        : <div className="table-wrap"><table><thead><tr><th>Nombre completo</th><th>Teléfono</th><th>Alta</th><th><span className="sr-only">Acciones</span></th></tr></thead>
          <tbody>{data.items.map(p => <tr key={p.id}><td><b>{p.name}</b></td><td>{p.phone || '—'}</td>
            <td>{new Date(p.createdAt).toLocaleDateString('es-MX')}</td><td><button className="link" aria-label={'Editar a ' + p.name}
              onClick={() => {setEdit(p); setNotice('')}}>Editar</button></td></tr>)}</tbody></table></div>}
      {data && data.pages > 1 && <div className="pager"><button disabled={!page} onClick={() => setPage(p => p-1)}>Anterior</button>
        <span>{page+1} de {data.pages}</span><button disabled={page+1 >= data.pages} onClick={() => setPage(p => p+1)}>Siguiente</button></div>}
    </section></>}</>
}
