import { useEffect, useState, type FormEvent } from 'react'
import { api, ApiError, message } from './api'

type Service = {id: string; name: string; priceMxn: number; active: boolean; version: number}
const pesos = new Intl.NumberFormat('es-MX', {style:'currency', currency:'MXN'})

export function Catalog({ admin }: {admin: boolean}) {
  const [items, setItems] = useState<Service[] | null>(null)
  const [selected, setSelected] = useState<Service | 'new' | null>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const item = selected && selected !== 'new' ? selected : null
  async function refresh() {
    setError('')
    try { setItems(await api<Service[]>('/services')) } catch (e) { setError(message(e)) }
  }
  useEffect(() => { void refresh() }, [])
  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const data = new FormData(event.currentTarget)
    const values = {name: data.get('name'), priceMxn: data.get('price')}
    setBusy(true); setError(''); setNotice('')
    try {
      if (item) await api('/services/'+item.id, 'PUT', {...values, active: data.get('state')==='active', version:item.version})
      else await api('/services', 'POST', values)
      setSelected(null); setNotice('Servicio guardado.'); await refresh()
    } catch (e) {
      if (e instanceof ApiError && e.status===409) {
        setSelected(null); await refresh(); setError('Otro usuario actualizó el servicio. Revisa su precio y vuelve a editar.')
      } else setError(message(e))
    } finally { setBusy(false) }
  }
  return <><div className="section-head"><h1>Servicios dentales</h1>
    {admin && !selected && <button className="primary" onClick={() => {setSelected('new');setNotice('')}}>Registrar servicio</button>}</div>
    {error && <p role="alert">{error}</p>}<p role="status">{notice}</p>
    {selected ? <section className="sheet"><h2>{item ? 'Editar servicio' : 'Nuevo servicio'}</h2><form onSubmit={save}>
      <label>Nombre del servicio<input name="name" required maxLength={120} defaultValue={item?.name}/></label>
      <label>Precio en MXN<input name="price" type="number" min="0" max="9999999999.99" step="0.01" required defaultValue={item?.priceMxn}/></label>
      {item && <label>Estado<select name="state" defaultValue={item.active ? 'active' : 'inactive'}><option value="active">Activo</option><option value="inactive">Inactivo</option></select></label>}
      <div className="actions"><button disabled={busy} className="primary">Guardar servicio</button>
        <button disabled={busy} type="button" onClick={() => setSelected(null)}>Cancelar</button></div>
    </form></section> : <section className="sheet"><h2>Catálogo del consultorio</h2>
      {items === null ? <p>{error ? <button onClick={refresh}>Reintentar</button> : 'Cargando servicios…'}</p>
        : !items.length ? <p className="empty">Sin servicios disponibles.</p>
        : <ul>{items.map(s => <li className="dentist-row" key={s.id}><div><b>{s.name}</b><small>{pesos.format(s.priceMxn)} MXN{!s.active && ' · Inactivo'}</small></div>
          {admin && <button onClick={() => {setSelected(s);setNotice('')}}>Editar</button>}</li>)}</ul>}
    </section>}</>
}
