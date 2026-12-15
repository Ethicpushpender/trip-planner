import { useState, type FormEvent } from 'react'
import { BusyButton, Field } from '../components/ui'
import { api, ApiError, type UserInfo } from '../lib/api'
import { useSession } from '../lib/session'

export function AuthPage() {
  const { signIn } = useSession()
  const [mode, setMode] = useState<'login' | 'register'>('login')
  const [form, setForm] = useState({ name: '', email: '', password: '' })
  const [error, setError] = useState<string | null>(null)
  const [fields, setFields] = useState<Record<string, string>>({})

  async function submit(e?: FormEvent) {
    e?.preventDefault()
    setError(null)
    setFields({})
    try {
      const body = mode === 'login' ? { email: form.email, password: form.password } : form
      const res = await api.post<{ token: string; user: UserInfo }>(`/auth/${mode}`, body)
      signIn(res.token, res.user)
    } catch (err) {
      if (err instanceof ApiError) { setError(err.fields ? null : err.message); setFields(err.fields ?? {}) }
      else setError('Something went wrong. Try again.')
    }
  }

  return (
    <div className="grid min-h-screen md:grid-cols-[1.1fr_1fr]">
      <section className="flex flex-col justify-between bg-[#12343b] p-8 text-white md:p-14">
        <p className="font-display text-3xl">Anand<span className="text-[#f2a007]">Utsav</span></p>
        <div className="py-10">
          {/* The itinerary route is the product's signature, so it is also the first thing a visitor sees. */}
          <ol className="max-w-md space-y-5 border-l-2 border-dashed border-white/30 pl-6">
            {[
              ['Tell us the trip', 'Destination, dates, group size and budget.'],
              ['Get a day-by-day plan', 'Itinerary, transport and stay options, with every unverified detail flagged.'],
              ['See what it costs', 'A budget you can edit line by line, per person and per day.'],
              ['Invite the group', 'WhatsApp invitations in Hindi, English or Hinglish.'],
            ].map(([title, text]) => (
              <li key={title} className="relative">
                <span className="absolute -left-[33px] top-1.5 h-3.5 w-3.5 rounded-full border-2 border-[#f2a007] bg-[#12343b]" />
                <p className="text-xl font-semibold">{title}</p>
                <p className="text-white/70">{text}</p>
              </li>
            ))}
          </ol>
        </div>
        <p className="text-sm text-white/50">Travel and event planning for group organizers.</p>
      </section>

      <section className="flex items-center justify-center p-6 md:p-14">
        {/* Enter in a field clicks the submit button, so the button's handler is the single submit path. */}
        <form onSubmit={(e) => e.preventDefault()} className="w-full max-w-sm space-y-4" noValidate>
          <h1 className="text-3xl">{mode === 'login' ? 'Sign in' : 'Create your account'}</h1>
          {mode === 'register' && (
            <Field label="Your name" error={fields.name}>
              <input className="input" autoComplete="name" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} required />
            </Field>
          )}
          <Field label="Email" error={fields.email}>
            <input className="input" type="email" autoComplete="email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} required />
          </Field>
          <Field label="Password" error={fields.password} hint={mode === 'register' ? 'At least 8 characters.' : undefined}>
            <input className="input" type="password" autoComplete={mode === 'login' ? 'current-password' : 'new-password'} value={form.password}
              onChange={(e) => setForm({ ...form, password: e.target.value })} required />
          </Field>
          {error && <p className="text-danger" role="alert">{error}</p>}
          <BusyButton type="submit" className="btn btn-primary w-full" onClick={() => submit()}>{mode === 'login' ? 'Sign in' : 'Create account'}</BusyButton>
          <p className="text-muted">
            {mode === 'login' ? 'New here?' : 'Already have an account?'}{' '}
            <button type="button" className="font-semibold text-brand underline" onClick={() => { setMode(mode === 'login' ? 'register' : 'login'); setError(null); setFields({}) }}>
              {mode === 'login' ? 'Create an account' : 'Sign in'}
            </button>
          </p>
        </form>
      </section>
    </div>
  )
}
