import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, Navigate } from 'react-router'
import { api } from '../api'
import { useData } from '../data'
import { useI18n } from '../i18n'
import { partRows, type BuildParts } from '../savedBuild'
import { Confirm, Dialog, Loading, PageHead, Problem, useToast } from '../ui'

interface Build extends BuildParts {
  id: number
  totalPrice: number | null
  shareToken: string | null
}

export function Builds() {
  const { t, money, problems } = useI18n()
  const { user } = useData()
  const toast = useToast()
  const [builds, setBuilds] = useState<Build[]>()
  const [error, setError] = useState<unknown>()
  const [deleting, setDeleting] = useState<Build>()
  const [sharing, setSharing] = useState<number>()
  const shared = builds?.find(b => b.id === sharing)

  const load = useCallback(() => {
    setError(undefined)
    api<Build[]>('GET', '/builds/me').then(setBuilds, setError)
  }, [])
  useEffect(() => { if (user) load() }, [user, load])

  if (user === null) return <Navigate to="/login?next=/builds" replace />

  async function remove(build: Build) {
    setDeleting(undefined)
    try {
      await api('DELETE', `/builds/${build.id}`)
      setBuilds(old => old?.filter(b => b !== build))
      toast(t('builds.deleted'))
    } catch (e) {
      toast(problems(e)[0], true)
    }
  }

  return (
    <main>
      <PageHead title={t('builds.title')} lead={t('builds.lead')}>
        <Link className="btn" to="/configurator">{t('builds.new')}</Link>
      </PageHead>
      <div className="wrap band">
        {error !== undefined ? <Problem error={error} retry={load} /> : !builds ? <Loading /> : builds.length === 0 && <p>{t('builds.empty')}</p>}
        {builds?.map(b => (
          <article className="build" key={b.id}>
            <div className="build-head">
              <div>
                <h2>{b.name}</h2>
                <p>{t('builds.power', { draw: b.totalPowerConsumption })}</p>
              </div>
              <span className="price">{money(b.totalPrice)}</span>
            </div>
            <dl className="specs">
              {partRows(b).map(([type, parts]) => (
                <div key={type}>
                  <dt>{t(`type.${type}`)}</dt>
                  <dd>{parts.length === 0 ? t('common.none') : parts.map((p, i) => (
                    <Link key={i} to={`/catalog/${p.id}`}>{p.name}</Link>
                  ))}</dd>
                </div>
              ))}
            </dl>
            <div className="row build-actions">
              <button className="btn small ghost" onClick={() => setSharing(b.id)} aria-label={`${t(b.shareToken ? 'share.shared' : 'share.share')}: ${b.name}`}>
                {t(b.shareToken ? 'share.shared' : 'share.share')}
              </button>
              <button className="link danger" onClick={() => setDeleting(b)} aria-label={`${t('common.delete')}: ${b.name}`}>{t('common.delete')}</button>
            </div>
          </article>
        ))}
      </div>
      {shared && (
        <Share build={shared} onClose={() => setSharing(undefined)}
          onChange={shareToken => setBuilds(old => old?.map(b => b.id === shared.id ? { ...b, shareToken } : b))} />
      )}
      {deleting && (
        <Confirm text={t('builds.deleteAsk', { name: deleting.name })} yes={t('common.delete')}
          onYes={() => remove(deleting)} onClose={() => setDeleting(undefined)} />
      )}
    </main>
  )
}

function Share({ build, onClose, onChange }: { build: Build; onClose(): void; onChange(token: string | null): void }) {
  const { t } = useI18n()
  const toast = useToast()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<unknown>()
  const [copied, setCopied] = useState<boolean>()
  const field = useRef<HTMLInputElement>(null)
  const link = build.shareToken && `${location.origin}/shared/${build.shareToken}`

  async function change(share: boolean) {
    setBusy(true)
    setError(undefined)
    try {
      const saved = await api<Build | null>(share ? 'POST' : 'DELETE', `/builds/${build.id}/share`)
      onChange(saved?.shareToken ?? null)
      if (!share) toast(t('share.stopped'))
    } catch (e) {
      setError(e)
    } finally {
      setBusy(false)
    }
  }

  async function copy() {
    try {
      await navigator.clipboard.writeText(link!)
      setCopied(true)
    } catch {
      // Without https the browser may refuse; then the visitor copies the marked text
      field.current!.select()
      setCopied(false)
    }
  }

  return (
    <Dialog title={t('share.title', { name: build.name })} onClose={onClose}>
      {error !== undefined && <Problem error={error} />}
      {link ? (
        <>
          <label className="field">
            {t('share.link')}
            <input ref={field} readOnly value={link} onFocus={e => e.target.select()} />
          </label>
          <div className="row">
            <button className="btn" onClick={copy}>{t('share.copy')}</button>
            <Link className="btn ghost" to={`/shared/${build.shareToken}`}>{t('share.open')}</Link>
          </div>
          {/* Here and not in a toast, which would be behind the dialog */}
          <p role="status" hidden={copied === undefined}>{copied !== undefined && t(copied ? 'share.copied' : 'share.copyFailed')}</p>
          <p className="hint">{t('share.stopHint')}</p>
          <button className="link danger start" disabled={busy} onClick={() => change(false)}>{t('share.stop')}</button>
        </>
      ) : (
        <>
          <p>{t('share.about')}</p>
          <div className="row end">
            <button className="btn ghost" onClick={onClose}>{t('common.cancel')}</button>
            <button className="btn" disabled={busy} onClick={() => change(true)}>{t('share.make')}</button>
          </div>
        </>
      )}
    </Dialog>
  )
}
