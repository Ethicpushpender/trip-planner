import { LogOut, Monitor, Moon, Sun } from 'lucide-react'
import { useState } from 'react'
import { PageHeader } from '../components/ui'
import { useSession } from '../lib/session'

type Theme = 'light' | 'dark' | 'system'

function applyTheme(t: Theme) {
  localStorage.setItem('theme', t)
  const dark = t === 'dark' || (t === 'system' && matchMedia('(prefers-color-scheme: dark)').matches)
  document.documentElement.classList.toggle('dark', dark)
}

export function SettingsPage() {
  const { user, ai, signOut } = useSession()
  const [theme, setTheme] = useState<Theme>(() => (localStorage.getItem('theme') as Theme) || 'system')
  const live = ai?.mode === 'LIVE'

  return (
    <>
      <PageHeader title="Settings" />
      <div className="max-w-2xl space-y-5">
        <section className="card p-5">
          <h2 className="mb-3 text-xl">Appearance</h2>
          <div className="flex flex-wrap gap-2" role="radiogroup" aria-label="Theme">
            {([['light', 'Light', Sun], ['dark', 'Dark', Moon], ['system', 'Match device', Monitor]] as const).map(([value, text, Icon]) => (
              <button key={value} role="radio" aria-checked={theme === value} onClick={() => { setTheme(value); applyTheme(value) }}
                className={`btn ${theme === value ? 'btn-primary' : ''}`}><Icon size={16} /> {text}</button>
            ))}
          </div>
        </section>

        <section className="card p-5">
          <h2 className="mb-3 flex flex-wrap items-center gap-2 text-xl">AI planning <span className={`tag ${live ? 'tag-ok' : 'tag-warn'}`}>{live ? 'Live' : 'Mock development mode'}</span></h2>
          {ai ? (
            <>
              <p className="max-w-prose">{ai.detail}</p>
              <dl className="mt-3 grid grid-cols-2 gap-3 text-[15px]">
                <div><dt className="text-sm text-muted">Provider</dt><dd>{ai.provider}</dd></div>
                <div><dt className="text-sm text-muted">Model</dt><dd>{ai.model ?? 'None'}</dd></div>
              </dl>
              {!live && <p className="mt-3 max-w-prose text-[15px] text-muted">To use a real model, the person running the server sets LLM_PROVIDER and LLM_API_KEY in the backend environment and restarts it. The key is never sent to this browser.</p>}
            </>
          ) : <p className="text-muted">AI status is not available.</p>}
        </section>

        <section className="card p-5">
          <h2 className="mb-3 text-xl">Account</h2>
          <p className="font-semibold">{user?.name}</p>
          <p className="text-muted">{user?.email}</p>
          <button className="btn mt-4" onClick={signOut}><LogOut size={16} /> Sign out</button>
        </section>
      </div>
    </>
  )
}
