import { Copy, MessageCircle, RefreshCw, Save, Trash2 } from 'lucide-react'
import { useEffect, useState } from 'react'
import { api, type Invitation, type Profile } from '../lib/api'
import { inr, label, numOrNull, whatsappUrl } from '../lib/format'
import { INVITATION_STYLES, LANGUAGES } from '../lib/options'
import { BusyButton, Field, Select, Toggle, useLoad, useToast } from './ui'

interface Props {
  /** "/trips/12" or "/events/3". */
  base: string
  kind: 'trip' | 'event'
  spiritual: boolean
  branded: boolean
  defaults: { pricePerPerson?: number | null; meetingPoint?: string | null }
  invitations: Invitation[]
  onChanged: () => void
  languages?: string[]
}

const GREETINGS = ['', 'Hare Krishna', 'Radhe Radhe']
const lines = (text: string) => text.split('\n').map((s) => s.trim()).filter(Boolean)

export function InvitationPanel({ base, kind, spiritual, branded, defaults, invitations, onChanged, languages }: Props) {
  const toast = useToast()
  const { data: profile } = useLoad(() => api.get<Profile>('/profile'), [])
  const [form, setForm] = useState({
    style: 'DETAILED', language: 'ENGLISH', branded, greeting: '', customGreeting: '',
    pricePerPerson: defaults.pricePerPerson ? String(Math.round(defaults.pricePerPerson)) : '',
    inclusions: '', exclusions: '', meetingPoint: defaults.meetingPoint ?? '', contact: '', registration: '',
  })
  const [current, setCurrent] = useState<Invitation | null>(invitations[0] ?? null)
  const [text, setText] = useState(invitations[0]?.message ?? '')
  const [variant, setVariant] = useState(0)

  // Devotional greeting is offered by default only for spiritual trips, using the profile's preferred one.
  useEffect(() => {
    if (profile && spiritual && form.greeting === '') {
      const g = profile.defaultGreeting ?? ''
      setForm((f) => (GREETINGS.includes(g) ? { ...f, greeting: g } : g ? { ...f, greeting: 'custom', customGreeting: g } : f))
    }
  }, [profile]) // eslint-disable-line react-hooks/exhaustive-deps

  const set = (patch: Partial<typeof form>) => setForm((f) => ({ ...f, ...patch }))
  const dirty = current != null && text !== current.message

  async function generate(nextVariant: number) {
    try {
      const inv = await api.post<Invitation>(`${base}/invitations`, {
        style: form.style, language: form.language, branded: form.branded,
        greeting: form.greeting === 'custom' ? form.customGreeting : form.greeting,
        pricePerPerson: numOrNull(form.pricePerPerson), inclusions: lines(form.inclusions), exclusions: lines(form.exclusions),
        meetingPoint: form.meetingPoint || null, contact: form.contact || null, registration: form.registration || null, variant: nextVariant,
      })
      setVariant(nextVariant)
      setCurrent(inv)
      setText(inv.message)
      onChanged()
    } catch (e) { toast.error(e) }
  }

  async function saveEdit() {
    if (!current) return
    try {
      const inv = await api.put<Invitation>(`${base}/invitations/${current.id}`, { message: text })
      setCurrent(inv)
      onChanged()
      toast.ok('Message saved')
    } catch (e) { toast.error(e) }
  }

  async function copy() {
    try { await navigator.clipboard.writeText(text); toast.ok('Message copied') } catch { toast.error('Copying is blocked by the browser. Select the text and copy it manually.') }
  }

  async function remove(inv: Invitation) {
    try {
      await api.del(`${base}/invitations/${inv.id}`)
      if (current?.id === inv.id) { setCurrent(null); setText('') }
      onChanged()
    } catch (e) { toast.error(e) }
  }

  return (
    <div className="grid gap-5 lg:grid-cols-[minmax(0,5fr)_minmax(0,6fr)]">
      <div className="card space-y-4 p-4">
        <p className="font-semibold">Invitation details</p>
        <div className="grid gap-3 sm:grid-cols-2">
          <Field label="Style"><Select value={form.style} onChange={(v) => set({ style: v })} options={INVITATION_STYLES} /></Field>
          <Field label="Language"><Select value={form.language} onChange={(v) => set({ language: v })} options={LANGUAGES.filter((l) => !languages || languages.includes(l.value))} /></Field>
          <Field label="Greeting">
            <Select value={form.greeting} onChange={(v) => set({ greeting: v })}
              options={[{ value: '', label: 'No greeting' }, { value: 'Hare Krishna', label: 'Hare Krishna' }, { value: 'Radhe Radhe', label: 'Radhe Radhe' }, { value: 'custom', label: 'Custom…' }]} />
          </Field>
          {form.greeting === 'custom'
            ? <Field label="Custom greeting"><input className="input" maxLength={60} value={form.customGreeting} onChange={(e) => set({ customGreeting: e.target.value })} /></Field>
            : <Field label={kind === 'trip' ? 'Price per person (₹)' : 'Entry contribution (₹)'} hint={kind === 'event' ? 'Leave empty for a free event.' : undefined}>
                <input className="input" type="number" min={0} value={form.pricePerPerson} onChange={(e) => set({ pricePerPerson: e.target.value })} />
              </Field>}
          {form.greeting === 'custom' && (
            <Field label={kind === 'trip' ? 'Price per person (₹)' : 'Entry contribution (₹)'}>
              <input className="input" type="number" min={0} value={form.pricePerPerson} onChange={(e) => set({ pricePerPerson: e.target.value })} />
            </Field>
          )}
        </div>
        <div className="grid gap-3 sm:grid-cols-2">
          <Field label="Inclusions" hint="One per line."><textarea className="input" rows={3} value={form.inclusions} onChange={(e) => set({ inclusions: e.target.value })} placeholder={'AC bus travel\nStay\nMeals'} /></Field>
          <Field label="Exclusions" hint="One per line."><textarea className="input" rows={3} value={form.exclusions} onChange={(e) => set({ exclusions: e.target.value })} placeholder={'Personal expenses'} /></Field>
        </div>
        {kind === 'trip' && <Field label="Meeting point"><input className="input" value={form.meetingPoint} onChange={(e) => set({ meetingPoint: e.target.value })} /></Field>}
        <div className="grid gap-3 sm:grid-cols-2">
          <Field label="Booking contact" hint={form.branded && (profile?.whatsappNumber || profile?.phone) ? `Empty uses ${profile?.whatsappNumber ?? profile?.phone} from your profile.` : 'Left out of the message if empty.'}>
            <input className="input" value={form.contact} onChange={(e) => set({ contact: e.target.value })} />
          </Field>
          <Field label="Registration instructions"><input className="input" value={form.registration} onChange={(e) => set({ registration: e.target.value })} placeholder="Reply YES with names" /></Field>
        </div>
        <Toggle checked={form.branded} onChange={(v) => set({ branded: v })}>Branded as {profile?.businessName ?? 'your business'}</Toggle>
        <div className="flex flex-wrap gap-2">
          <BusyButton className="btn btn-primary" busyText="Writing…" onClick={() => generate(0)}>Generate invitation</BusyButton>
          {current && <BusyButton className="btn" busyText="Writing…" onClick={() => generate(variant + 1)}><RefreshCw size={16} /> Regenerate</BusyButton>}
        </div>
      </div>

      <div className="space-y-4">
        <div className="card p-4">
          <div className="mb-2 flex flex-wrap items-center justify-between gap-2">
            <p className="font-semibold">Message</p>
            {current && <span className="text-sm text-muted">{label(current.style)}, {label(current.language)}{current.edited ? ', edited' : ''}{current.aiMode === 'MOCK' ? ', mock mode' : ''}</span>}
          </div>
          {current ? (
            <>
              <textarea className="input min-h-[340px] whitespace-pre-wrap leading-relaxed" value={text} onChange={(e) => setText(e.target.value)} aria-label="Invitation message" />
              <p className="mt-1 text-sm text-muted">{text.length} characters. Edit freely before sharing.</p>
              <div className="mt-3 flex flex-wrap gap-2">
                <button className="btn" onClick={copy}><Copy size={16} /> Copy message</button>
                {dirty && <BusyButton className="btn" onClick={saveEdit}><Save size={16} /> Save changes</BusyButton>}
                <a className="btn btn-accent" href={whatsappUrl(text)} target="_blank" rel="noopener noreferrer"><MessageCircle size={16} /> Share on WhatsApp</a>
              </div>
              <p className="mt-2 text-sm text-muted">WhatsApp opens with the message filled in. You choose the chat or group and press send yourself.</p>
            </>
          ) : (
            <p className="text-muted">Fill in the details and generate an invitation. {defaults.pricePerPerson ? `The price is prefilled from this plan (${inr(defaults.pricePerPerson)}).` : ''}</p>
          )}
        </div>

        {invitations.length > 0 && (
          <div className="card p-4">
            <p className="mb-2 font-semibold">Saved invitations</p>
            <ul className="divide-y divide-line">
              {invitations.map((inv) => (
                <li key={inv.id} className="flex items-center gap-2 py-2">
                  <button className={`min-w-0 flex-1 truncate text-left hover:underline ${current?.id === inv.id ? 'font-semibold' : ''}`} onClick={() => { setCurrent(inv); setText(inv.message) }}>
                    {label(inv.style)}, {label(inv.language)}: <span className="text-muted">{inv.message.replace(/\s+/g, ' ').slice(0, 70)}</span>
                  </button>
                  <button className="btn btn-quiet btn-danger btn-sm" onClick={() => remove(inv)} aria-label="Delete invitation"><Trash2 size={15} /></button>
                </li>
              ))}
            </ul>
          </div>
        )}
      </div>
    </div>
  )
}
