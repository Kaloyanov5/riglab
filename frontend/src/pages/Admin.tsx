import { useMemo, useState, type FormEvent } from 'react'
import { Link, Navigate } from 'react-router'
import { api, ApiError } from '../api'
import { useData } from '../data'
import { useI18n } from '../i18n'
import { requestField, specLabel, SPECS, TYPES, type Part, type PartType, type Spec } from '../parts'
import { Confirm, Dialog, Loading, PageHead, PartImage, Problem, useToast, WithParts } from '../ui'
import { Pages } from './Catalog'

const PAGE_SIZE = 20

export function Admin() {
  const { t } = useI18n()
  const { user } = useData()
  const [editing, setEditing] = useState<Part | 'new'>()

  if (user === undefined) return <main><PageHead title={t('admin.title')} /><div className="wrap band"><Loading /></div></main>
  if (user === null) return <Navigate to="/login?next=/admin" replace />
  if (user.role !== 'ADMIN') return <main><PageHead title={t('admin.title')} lead={t('admin.denied')} /></main>
  return (
    <main>
      <PageHead title={t('admin.title')} lead={t('admin.lead')}>
        <button className="btn" onClick={() => setEditing('new')}>{t('admin.add')}</button>
      </PageHead>
      <div className="wrap band">
        <WithParts>{parts => (
          <>
            <PartsTable parts={parts} onEdit={setEditing} />
            {editing && <PartForm part={editing === 'new' ? undefined : editing} parts={parts} onClose={() => setEditing(undefined)} />}
          </>
        )}</WithParts>
      </div>
    </main>
  )
}

function PartsTable({ parts, onEdit }: { parts: Part[]; onEdit(part: Part): void }) {
  const { t, money, problems } = useI18n()
  const { loadParts } = useData()
  const toast = useToast()
  const [type, setType] = useState('')
  const [search, setSearch] = useState('')
  const [wantedPage, setPage] = useState(1)
  const [deleting, setDeleting] = useState<Part>()

  const found = parts
    .filter(p => (!type || p.type === type) && `${p.brand} ${p.name}`.toLowerCase().includes(search.trim().toLowerCase()))
    .sort((a, b) => a.name.localeCompare(b.name, 'en', { numeric: true }))
  const pages = Math.max(1, Math.ceil(found.length / PAGE_SIZE))
  const page = Math.min(wantedPage, pages)

  async function remove(part: Part) {
    setDeleting(undefined)
    try {
      await api('DELETE', `/components/${part.id}`)
      toast(t('admin.deleted'))
      await loadParts()
    } catch (e) {
      toast(problems(e)[0], true)
    }
  }

  return (
    <>
      <div className="admin-tools">
        <select value={type} onChange={e => { setType(e.target.value); setPage(1) }} aria-label={t('admin.type')}>
          <option value="">{t('common.all')}</option>
          {TYPES.map(x => <option key={x} value={x}>{t(`types.${x}`)}</option>)}
        </select>
        <input type="search" value={search} onChange={e => { setSearch(e.target.value); setPage(1) }}
          placeholder={t('admin.search')} aria-label={t('admin.search')} />
        <p role="status">{t('catalog.found', { count: found.length })}</p>
      </div>
      <table className="admin">
        <thead>
          <tr>
            <th scope="col">{t('admin.name')}</th><th scope="col">{t('admin.type')}</th>
            <th scope="col">{t('common.price')}</th><th scope="col">{t('admin.actions')}</th>
          </tr>
        </thead>
        <tbody>
          {found.slice((page - 1) * PAGE_SIZE, page * PAGE_SIZE).map(p => (
            <tr key={p.id}>
              <td><div className="slot-part"><PartImage part={p} /><div><Link to={`/catalog/${p.id}`}>{p.name}</Link><span className="facts">{p.brand}</span></div></div></td>
              <td>{t(`type.${p.type}`)}</td>
              <td className="money">{money(p.price)}</td>
              <td>
                <button className="btn small ghost" onClick={() => onEdit(p)} aria-label={`${t('admin.edit')}: ${p.name}`}>{t('admin.edit')}</button>
                <button className="link danger" onClick={() => setDeleting(p)} aria-label={`${t('common.delete')}: ${p.name}`}>{t('common.delete')}</button>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
      {pages > 1 && <Pages page={page} pages={pages} onPage={setPage} />}
      {deleting && (
        <Confirm text={t('admin.deleteAsk', { name: deleting.name })} yes={t('common.delete')}
          onYes={() => remove(deleting)} onClose={() => setDeleting(undefined)} />
      )}
    </>
  )
}

function PartForm({ part, parts, onClose }: { part?: Part; parts: Part[]; onClose(): void }) {
  const { t, message } = useI18n()
  const { loadParts } = useData()
  const toast = useToast()
  const [type, setType] = useState<PartType | ''>(part?.type ?? '')
  const [error, setError] = useState<unknown>()
  const [saving, setSaving] = useState(false)
  const fields = error instanceof ApiError ? error.fields : {}

  async function save(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const data = new FormData(e.currentTarget)
    const read = (name: string, kind: Spec['kind']) => {
      const value = String(data.get(name) ?? '').trim()
      if (!value) return null
      return kind === 'number' ? Number(value) : kind === 'yesno' ? value === 'true' : value
    }
    const body: Record<string, unknown> = {
      name: read('name', 'text'), brand: read('brand', 'text'), type,
      price: read('price', 'number'), powerConsumption: read('powerConsumption', 'number'), imageUrl: read('imageUrl', 'text'),
    }
    for (const spec of type ? SPECS[type] : []) body[requestField(type as PartType, spec.key)] = read(`spec.${spec.key}`, spec.kind)

    setSaving(true)
    setError(undefined)
    try {
      await (part ? api('PUT', `/components/${part.id}`, body) : api('POST', '/components', body))
      toast(t('admin.saved'))
      onClose()
      await loadParts()
    } catch (e) {
      setError(e)
      setSaving(false)
    }
  }

  const own = (name: string, label: string, value: unknown, props: Record<string, unknown> = {}) => (
    <label className="field">
      {label}
      <input name={name} defaultValue={value == null ? '' : String(value)} maxLength={255} aria-invalid={!!fields[name]} {...props} />
      {fields[name] && <span className="field-error">{message(fields[name])}</span>}
    </label>
  )

  return (
    <Dialog title={t(part ? 'admin.editTitle' : 'admin.addTitle')} onClose={onClose} wide>
      <form className="part-form" onSubmit={save}>
        {own('name', t('admin.name'), part?.name, { required: true })}
        {own('brand', t('admin.brand'), part?.brand, { required: true })}
        <label className="field">
          {t('admin.type')}
          <select value={type} required onChange={e => setType(e.target.value as PartType)}>
            <option value="" disabled />
            {TYPES.map(x => <option key={x} value={x}>{t(`type.${x}`)}</option>)}
          </select>
        </label>
        {own('price', t('admin.price'), part?.price, { type: 'number', min: 0.01, step: 0.01 })}
        {own('powerConsumption', t('admin.power'), part?.powerConsumption, { type: 'number', min: 0 })}
        <div>
          {own('imageUrl', t('admin.image'), part?.imageUrl.startsWith('/images/categories/') ? '' : part?.imageUrl)}
          <small>{t('admin.imageHint')}</small>
        </div>
        {/* A new key per type starts with empty fields when the type changes */}
        {type && SPECS[type].map(spec => (
          <SpecInput key={type + spec.key} spec={spec} type={type} parts={parts}
            value={part?.type === type ? part.details?.[spec.key] : undefined} />
        ))}
        <div className="part-form-end">
          {error !== undefined && <Problem error={error} />}
          <div className="row end">
            <button type="button" className="btn ghost" onClick={onClose}>{t('common.cancel')}</button>
            <button className="btn" disabled={saving}>{t('admin.save')}</button>
          </div>
        </div>
      </form>
    </Dialog>
  )
}

function SpecInput({ spec, type, parts, value }: { spec: Spec; type: PartType; parts: Part[]; value: unknown }) {
  const { t } = useI18n()
  const name = `spec.${spec.key}`
  // Suggest values already in use, so "Micro-ATX" does not also become "mATX"
  const used = useMemo(() => spec.kind !== 'text' ? []
    : [...new Set(parts.filter(p => p.type === type).map(p => p.details?.[spec.key]))].filter(v => typeof v === 'string').sort(),
  [parts, spec, type])
  return (
    <label className="field">
      {t(specLabel(spec.key))}{spec.unit && ` (${spec.unit})`}
      {spec.kind === 'yesno' ? (
        <select name={name} defaultValue={value === undefined ? '' : String(value)}>
          <option value="">{t('admin.unknown')}</option>
          <option value="true">{t('common.yes')}</option>
          <option value="false">{t('common.no')}</option>
        </select>
      ) : (
        <input name={name} defaultValue={value === undefined ? '' : String(value)} required={spec.required} maxLength={255}
          list={used.length ? `list-${spec.key}` : undefined}
          {...(spec.kind === 'number' && { type: 'number', min: 0, step: spec.step ?? 1 })} />
      )}
      {used.length > 0 && <datalist id={`list-${spec.key}`}>{used.map(v => <option key={v as string} value={v as string} />)}</datalist>}
    </label>
  )
}
