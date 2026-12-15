import { Plus, X } from 'lucide-react'
import { useEffect, useState } from 'react'
import { BusyButton, ErrorNote, Field, Loading, PageHeader, useToast } from '../components/ui'
import { api, ApiError, type Profile } from '../lib/api'

const MAX_LOGO_BYTES = 280_000

export function ProfilePage() {
  const toast = useToast()
  const [p, setP] = useState<Profile | null>(null)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [service, setService] = useState('')

  const load = () => api.get<Profile>('/profile').then((d) => { setP(d); setLoadError(null) }).catch((e) => setLoadError(e.message))
  useEffect(() => { void load() }, [])

  if (loadError) return <ErrorNote message={loadError} onRetry={load} />
  if (!p) return <Loading />
  const set = (patch: Partial<Profile>) => { setP({ ...p, ...patch }); setErrors({}) }
  const text = (k: keyof Profile) => ({ value: (p[k] as string | undefined) ?? '', onChange: (e: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) => set({ [k]: e.target.value } as Partial<Profile>) })

  async function save() {
    if (!p!.businessName.trim()) { setErrors({ businessName: 'Enter the business name.' }); return }
    try {
      const body = Object.fromEntries(Object.entries(p!).map(([k, v]) => [k, v == null ? '' : v]))
      setP(await api.put<Profile>('/profile', { ...body, email: p!.email?.trim() || null }))
      toast.ok('Business profile saved')
    } catch (e) { if (e instanceof ApiError && e.fields) setErrors(e.fields); toast.error(e) }
  }
  async function reset() {
    if (!confirm('Reset to the AnandUtsav preset? Your logo, contact details, terms and colours are cleared.')) return
    try { setP(await api.post<Profile>('/profile/reset')); setErrors({}); toast.ok('Profile reset to the AnandUtsav preset') } catch (e) { toast.error(e) }
  }
  function pickLogo(file?: File) {
    if (!file) return
    if (!['image/png', 'image/jpeg'].includes(file.type)) { toast.error('Choose a PNG or JPEG image.'); return }
    if (file.size > MAX_LOGO_BYTES) { toast.error('The logo is too large. Use an image under 280 KB.'); return }
    const reader = new FileReader()
    reader.onload = () => set({ logoDataUrl: String(reader.result) })
    reader.readAsDataURL(file)
  }
  function addService() {
    const s = service.trim()
    if (s && !p!.services.includes(s)) set({ services: [...p!.services, s] })
    setService('')
  }

  return (
    <>
      <PageHeader title="Business Profile" subtitle="Shown on itineraries, quotations and invitations when branding is on for a trip or event."
        actions={<><BusyButton className="btn" onClick={reset}>Reset to AnandUtsav preset</BusyButton><BusyButton className="btn btn-primary" onClick={save}>Save profile</BusyButton></>} />
      <div className="grid gap-5 lg:grid-cols-[minmax(0,3fr)_minmax(0,2fr)]">
        <div className="space-y-5">
          <section className="card space-y-3 p-5">
            <h2 className="text-xl">Identity</h2>
            <div className="grid gap-3 sm:grid-cols-2">
              <Field label="Business name" error={errors.businessName}><input className="input" {...text('businessName')} /></Field>
              <Field label="Tagline" error={errors.tagline}><input className="input" {...text('tagline')} /></Field>
            </div>
            <div>
              <span className="label">Services</span>
              <div className="flex flex-wrap gap-2">
                {p.services.map((s) => (
                  <span key={s} className="tag tag-brand">{s}<button className="ml-1" onClick={() => set({ services: p.services.filter((x) => x !== s) })} aria-label={`Remove ${s}`}><X size={12} /></button></span>
                ))}
              </div>
              <form className="mt-2 flex gap-2" onSubmit={(e) => { e.preventDefault(); addService() }}>
                <input className="input max-w-xs" placeholder="Add a service" aria-label="New service" value={service} onChange={(e) => setService(e.target.value)} maxLength={80} />
                <button className="btn" type="submit" disabled={!service.trim()}><Plus size={16} /> Add</button>
              </form>
            </div>
          </section>

          <section className="card space-y-3 p-5">
            <h2 className="text-xl">Contact</h2>
            <p className="text-[15px] text-muted">Only what you enter here is printed. Empty fields are left out of documents and invitations.</p>
            <div className="grid gap-3 sm:grid-cols-2">
              <Field label="Website" error={errors.website}><input className="input" {...text('website')} /></Field>
              <Field label="Instagram" error={errors.instagram}><input className="input" {...text('instagram')} /></Field>
              <Field label="WhatsApp number" error={errors.whatsappNumber} hint="With country code, for example +91 98765 43210."><input className="input" type="tel" {...text('whatsappNumber')} /></Field>
              <Field label="Phone" error={errors.phone}><input className="input" type="tel" {...text('phone')} /></Field>
              <Field label="Email" error={errors.email}><input className="input" type="email" {...text('email')} /></Field>
              <Field label="Address" error={errors.address}><input className="input" {...text('address')} /></Field>
            </div>
          </section>

          <section className="card space-y-3 p-5">
            <h2 className="text-xl">Documents and invitations</h2>
            <div className="grid gap-3 sm:grid-cols-3">
              <Field label="Default greeting" error={errors.defaultGreeting} hint="For spiritual invitations."><input className="input" {...text('defaultGreeting')} placeholder="Hare Krishna" /></Field>
              <Field label="Default advance (%)" error={errors.defaultAdvancePercent}><input className="input" type="number" min={0} max={100} value={p.defaultAdvancePercent} onChange={(e) => set({ defaultAdvancePercent: Number(e.target.value) })} /></Field>
              <Field label="Default contingency (%)" error={errors.defaultContingencyPercent}><input className="input" type="number" min={0} max={100} value={p.defaultContingencyPercent} onChange={(e) => set({ defaultContingencyPercent: Number(e.target.value) })} /></Field>
            </div>
            <Field label="Invitation footer" error={errors.invitationFooter} hint="Added at the end of branded invitations."><textarea className="input" rows={2} {...text('invitationFooter')} /></Field>
            <Field label="Terms and conditions" error={errors.defaultTerms} hint="Printed on customer quotations. Left out when empty."><textarea className="input" rows={5} {...text('defaultTerms')} /></Field>
          </section>
        </div>

        <aside className="space-y-5">
          <section className="card space-y-3 p-5">
            <h2 className="text-xl">Logo and colours</h2>
            <div className="flex items-center gap-4">
              <div className="grid h-20 w-20 shrink-0 place-items-center overflow-hidden rounded-md border border-line bg-sunken text-sm text-muted">
                {p.logoDataUrl ? <img src={p.logoDataUrl} alt="Logo" className="max-h-full max-w-full object-contain" /> : 'No logo'}
              </div>
              <div className="space-y-2">
                <label className="btn btn-sm cursor-pointer">Upload logo<input type="file" accept="image/png,image/jpeg" className="sr-only" onChange={(e) => { pickLogo(e.target.files?.[0]); e.target.value = '' }} /></label>
                {p.logoDataUrl && <button className="btn btn-quiet btn-sm" onClick={() => set({ logoDataUrl: '' })}>Remove logo</button>}
                <p className="text-sm text-muted">PNG or JPEG, under 280 KB.</p>
                {errors.logoDataUrl && <p className="text-sm text-danger">{errors.logoDataUrl}</p>}
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              {([['primaryColor', 'Primary colour', '#12343b'], ['accentColor', 'Accent colour', '#f2a007']] as const).map(([k, title, fallback]) => (
                <Field key={k} label={title} error={errors[k]}>
                  <span className="flex gap-2">
                    <input type="color" className="h-10 w-12 shrink-0 rounded border border-line bg-surface" aria-label={`${title} picker`} value={/^#[0-9a-f]{6}$/i.test(p[k] ?? '') ? p[k] : fallback} onChange={(e) => set({ [k]: e.target.value })} />
                    <input className="input" {...text(k)} placeholder={fallback} />
                  </span>
                </Field>
              ))}
            </div>
          </section>

          <section className="card overflow-hidden">
            <p className="border-b border-line px-5 py-2 text-sm text-muted">Document header preview</p>
            <div className="flex items-center gap-3 p-5" style={{ borderTop: `6px solid ${p.primaryColor || '#12343b'}` }}>
              {p.logoDataUrl && <img src={p.logoDataUrl} alt="" className="h-12 w-12 object-contain" />}
              <div className="min-w-0">
                <p className="font-display text-2xl" style={{ color: 'var(--text)' }}>{p.businessName || 'Business name'}</p>
                {p.tagline && <p className="text-muted">{p.tagline}</p>}
              </div>
            </div>
            <div className="h-1.5" style={{ background: p.accentColor || '#f2a007' }} />
            <p className="px-5 py-3 text-sm text-muted">{[p.website, p.instagram, p.whatsappNumber || p.phone, p.email].filter(Boolean).join('  |  ') || 'No contact details entered.'}</p>
          </section>
        </aside>
      </div>
    </>
  )
}
