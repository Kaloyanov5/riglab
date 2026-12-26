import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { ApiError } from '../api'
import { useI18n, type Key } from '../i18n'
import { Loading, PageHead, Problem } from '../ui'

export function NotFound() {
  const { t } = useI18n()
  return (
    <main>
      <PageHead title={t('notfound.title')} lead={t('notfound.lead')}>
        <Link className="btn" to="/">{t('notfound.home')}</Link>
      </PageHead>
    </main>
  )
}

export function Privacy() {
  const { t } = useI18n()
  return (
    <main>
      <PageHead title={t('privacy.title')} />
      <div className="wrap band prose">
        {(['account', 'browser', 'captcha', 'limits'] as const).map(topic => (
          <section key={topic}>
            <h2>{t(`privacy.${topic}Title` as Key)}</h2>
            <p>{t(`privacy.${topic}` as Key)}</p>
            {topic === 'captcha' && <p><a href="https://policies.google.com/privacy" rel="noreferrer">{t('privacy.captchaLink')}</a></p>}
          </section>
        ))}
      </div>
    </main>
  )
}

interface Credit { file: string; title: string; author: string; licence: string; licenceUrl: string; source: string }

/** Reads images/credits.txt, the one place where photo sources are recorded. */
function readCredits(text: string): Credit[] {
  const entry = /^(\S+\.jpg)\n {2}"(.+)" by (.+)\n {2}Licence: (.+) \((\S+)\)\n {2}Source: (\S+)/gm
  return [...text.replaceAll('\r\n', '\n').matchAll(entry)]
    .map(([, file, title, author, licence, licenceUrl, source]) => ({ file, title, author, licence, licenceUrl, source }))
}

export function Credits() {
  const { t } = useI18n()
  const [credits, setCredits] = useState<Credit[]>()
  const [failed, setFailed] = useState(false)
  useEffect(() => {
    fetch('/images/credits.txt').then(r => r.ok ? r.text() : Promise.reject()).then(x => setCredits(readCredits(x)))
      .catch(() => setFailed(true))
  }, [])
  return (
    <main>
      <PageHead title={t('credits.title')} lead={t('credits.lead')} />
      <div className="wrap band">
        {failed ? <Problem error={new ApiError(0, 'NETWORK')} /> : !credits ? <Loading /> : (
          <ul className="credits">
            {credits.map(c => (
              <li key={c.file}>
                <img src={`/images/components/${c.file}`} alt="" loading="lazy" />
                <div>
                  <b lang="en">{c.title}</b>
                  <p>{t('credits.by', { author: c.author })}</p>
                  <p>
                    <a href={c.licenceUrl} rel="noreferrer">{t('credits.licence')}: {c.licence}</a>
                    <a href={c.source} rel="noreferrer">{t('credits.source')}</a>
                  </p>
                </div>
              </li>
            ))}
          </ul>
        )}
      </div>
    </main>
  )
}
