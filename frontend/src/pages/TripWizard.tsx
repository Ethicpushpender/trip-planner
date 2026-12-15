import { ArrowLeft, ArrowRight, Check, Loader2 } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useNavigate, useParams, useSearchParams } from 'react-router-dom'
import { Chips, ErrorNote, Field, Loading, PageHeader, Select, Toggle, useToast } from '../components/ui'
import { api, ApiError, type Profile, type Templates, type Trip } from '../lib/api'
import { addDays, daysBetween, fmtDate, inr, label, numOrNull } from '../lib/format'
import { ACCOMMODATION_TYPES, BUDGET_TIERS, FOOD_PREFERENCES, PACES, SPECIAL_REQUIREMENTS, TRANSPORT_MODES, TRIP_TYPES } from '../lib/options'

const STEPS = ['Basics', 'Dates and group', 'Budget', 'Travel and stay', 'Preferences', 'Review']

const nextSaturday = () => {
  const d = new Date()
  d.setDate(d.getDate() + ((6 - d.getDay() + 7) % 7 || 7) + 14)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

const blank = () => {
  const start = nextSaturday()
  return {
    name: '', destination: '', startLocation: '', tripType: 'SPIRITUAL_TOUR', departureDate: start, returnDate: addDays(start, 1),
    participants: '25', children: '0', seniors: '0', totalBudget: '', perPersonBudget: '', budgetTier: 'STANDARD',
    transportModes: ['BUS'] as string[], accommodationType: 'STANDARD_HOTEL', foodPreference: 'VEGETARIAN', pace: 'MODERATE',
    specialRequirements: [] as string[], additionalInstructions: '', distanceKm: '', meetingPoint: '', branded: true,
  }
}
type Form = ReturnType<typeof blank>

export function TripWizardPage() {
  const { id } = useParams()
  const editing = id != null
  const [params] = useSearchParams()
  const navigate = useNavigate()
  const toast = useToast()
  const [form, setForm] = useState<Form>(blank)
  const [step, setStep] = useState(0)
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [loadError, setLoadError] = useState<string | null>(null)
  const [ready, setReady] = useState(false)
  const [phase, setPhase] = useState<null | 'saving' | 'generating'>(null)
  const [profile, setProfile] = useState<Profile | null>(null)

  useEffect(() => {
    api.get<Profile>('/profile').then(setProfile).catch(() => {})
    if (editing) {
      api.get<Trip>(`/trips/${id}`).then((t) => {
        setForm({
          name: t.name, destination: t.destination, startLocation: t.startLocation, tripType: t.tripType, departureDate: t.departureDate, returnDate: t.returnDate,
          participants: String(t.participants), children: String(t.children), seniors: String(t.seniors), totalBudget: t.totalBudget ? String(t.totalBudget) : '',
          perPersonBudget: t.perPersonBudget ? String(t.perPersonBudget) : '', budgetTier: t.budgetTier, transportModes: t.transportModes,
          accommodationType: t.accommodationType, foodPreference: t.foodPreference, pace: t.pace, specialRequirements: t.specialRequirements,
          additionalInstructions: t.additionalInstructions ?? '', distanceKm: t.distanceKm ? String(t.distanceKm) : '', meetingPoint: t.meetingPoint ?? '', branded: t.branded,
        })
        setReady(true)
      }).catch((e) => setLoadError(e.message))
    } else if (params.get('template')) {
      api.get<Templates>('/templates').then((all) => {
        const tpl = all.trips.find((t) => t.id === params.get('template'))
        if (tpl) {
          const { days, participants, ...rest } = tpl.values
          setForm((f) => ({ ...f, ...rest, name: tpl.name, participants: String(participants ?? f.participants), returnDate: addDays(f.departureDate, (days ?? 2) - 1) }))
        }
      }).catch(() => {}).finally(() => setReady(true))
    } else setReady(true)
  }, [id]) // eslint-disable-line react-hooks/exhaustive-deps

  const set = (patch: Partial<Form>) => { setForm((f) => ({ ...f, ...patch })); setErrors({}) }
  const days = daysBetween(form.departureDate, form.returnDate)
  const people = Number(form.participants) || 0
  const total = numOrNull(form.totalBudget), perPerson = numOrNull(form.perPersonBudget)

  /** Checks only the fields of one step, so the organizer is never sent back from the review screen. */
  function validate(s: number) {
    const e: Record<string, string> = {}
    if (s === 0) {
      if (!form.name.trim()) e.name = 'Give the trip a name.'
      if (!form.destination.trim()) e.destination = 'Enter the destination.'
      if (!form.startLocation.trim()) e.startLocation = 'Enter where the group starts from.'
    }
    if (s === 1) {
      if (!form.departureDate) e.departureDate = 'Choose a departure date.'
      if (!form.returnDate) e.returnDate = 'Choose a return date.'
      else if (days === 0) e.returnDate = 'Return date cannot be before departure.'
      else if (days > 61) e.returnDate = 'Trips longer than 60 days are not supported.'
      if (people < 1) e.participants = 'At least one participant is needed.'
      if ((Number(form.children) || 0) + (Number(form.seniors) || 0) > people) e.children = 'Children and seniors together cannot exceed the participants.'
    }
    if (s === 2) {
      if ((total ?? 0) < 0 || (perPerson ?? 0) < 0) e.totalBudget = 'Budget cannot be negative.'
    }
    if (s === 3) {
      const km = numOrNull(form.distanceKm)
      if (form.distanceKm !== '' && (km == null || km <= 0 || km > 10000)) e.distanceKm = 'Enter a distance between 1 and 10,000 km, or leave it empty.'
    }
    setErrors(e)
    return Object.keys(e).length === 0
  }

  function next() { if (validate(step)) setStep(step + 1) }

  async function submit(generate: boolean) {
    for (let s = 0; s < 5; s++) if (!validate(s)) { setStep(s); return }
    const body = {
      ...form, participants: people, children: Number(form.children) || 0, seniors: Number(form.seniors) || 0,
      totalBudget: total, perPersonBudget: perPerson, distanceKm: numOrNull(form.distanceKm), meetingPoint: form.meetingPoint || null,
    }
    setPhase('saving')
    try {
      const trip = editing ? await api.put<Trip>(`/trips/${id}`, body) : await api.post<Trip>('/trips', body)
      if (generate) {
        setPhase('generating')
        try { await api.post(`/trips/${trip.id}/generate`) } catch (e) { toast.error(e) }
      }
      toast.ok(editing ? 'Trip saved' : 'Trip created')
      navigate(`/trips/${trip.id}`)
    } catch (e) {
      if (e instanceof ApiError && e.fields) setErrors(e.fields)
      toast.error(e)
      setPhase(null)
    }
  }

  if (loadError) return <ErrorNote message={loadError} />
  if (!ready) return <Loading />

  if (phase === 'generating') {
    return (
      <div className="mx-auto max-w-md py-16 text-center" role="status">
        <Loader2 className="mx-auto animate-spin text-brand" size={36} />
        <h1 className="mt-4 text-3xl">Building your plan</h1>
        <p className="mt-2 text-muted">Analysing the request, then preparing the itinerary, transport and stay options, budget and packing list. This can take up to a minute.</p>
      </div>
    )
  }

  const err = (k: string) => errors[k]

  return (
    <>
      <PageHeader title={editing ? 'Edit trip' : 'Create Trip'} subtitle={`Step ${step + 1} of ${STEPS.length}: ${STEPS[step]}`} />

      <ol className="no-print mb-6 flex gap-1.5" aria-label="Progress">
        {STEPS.map((s, i) => (
          <li key={s} className="flex-1">
            <button type="button" disabled={i > step} onClick={() => setStep(i)} aria-current={i === step ? 'step' : undefined} className="block w-full text-left disabled:cursor-default">
              <span className={`block h-1.5 rounded-full ${i < step ? 'bg-brand' : i === step ? 'bg-accent' : 'bg-line'}`} />
              <span className={`mt-1 hidden text-sm sm:block ${i === step ? 'font-semibold' : 'text-muted'}`}>{i + 1}. {s}</span>
            </button>
          </li>
        ))}
      </ol>

      <div className="card max-w-3xl space-y-5 p-5">
        {step === 0 && (
          <>
            <Field label="Trip or event name" error={err('name')}><input className="input" value={form.name} onChange={(e) => set({ name: e.target.value })} placeholder="Vrindavan Yatra" autoFocus /></Field>
            <div className="grid gap-4 sm:grid-cols-2">
              <Field label="Destination" error={err('destination')}><input className="input" value={form.destination} onChange={(e) => set({ destination: e.target.value })} placeholder="Vrindavan" /></Field>
              <Field label="Starting location" error={err('startLocation')}><input className="input" value={form.startLocation} onChange={(e) => set({ startLocation: e.target.value })} placeholder="Delhi" /></Field>
            </div>
            <Chips legend="Trip type" multi={false} options={TRIP_TYPES} value={[form.tripType]} onChange={(v) => set({ tripType: v[0] })} />
          </>
        )}

        {step === 1 && (
          <>
            <div className="grid gap-4 sm:grid-cols-3">
              <Field label="Departure date" error={err('departureDate')}>
                <input className="input" type="date" value={form.departureDate}
                  onChange={(e) => set({ departureDate: e.target.value, returnDate: e.target.value ? addDays(e.target.value, Math.max(0, days - 1)) : form.returnDate })} />
              </Field>
              <Field label="Return date" error={err('returnDate')}><input className="input" type="date" min={form.departureDate} value={form.returnDate} onChange={(e) => set({ returnDate: e.target.value })} /></Field>
              <Field label="Number of days" hint="Changes the return date.">
                <input className="input" type="number" min={1} max={61} value={days || ''} onChange={(e) => { const n = Number(e.target.value); if (n >= 1 && form.departureDate) set({ returnDate: addDays(form.departureDate, n - 1) }) }} />
              </Field>
            </div>
            <div className="grid gap-4 sm:grid-cols-3">
              <Field label="Participants" error={err('participants')} hint="Everyone travelling."><input className="input" type="number" min={1} value={form.participants} onChange={(e) => set({ participants: e.target.value })} /></Field>
              <Field label="Of which children" error={err('children')}><input className="input" type="number" min={0} value={form.children} onChange={(e) => set({ children: e.target.value })} /></Field>
              <Field label="Of which senior citizens"><input className="input" type="number" min={0} value={form.seniors} onChange={(e) => set({ seniors: e.target.value })} /></Field>
            </div>
          </>
        )}

        {step === 2 && (
          <>
            <div className="grid gap-4 sm:grid-cols-2">
              <Field label="Per person budget (₹)" error={err('perPersonBudget')} hint={perPerson && people ? `${inr(perPerson * people)} for ${people} people` : 'Scales when the group size changes.'}>
                <input className="input" type="number" min={0} value={form.perPersonBudget} onChange={(e) => set({ perPersonBudget: e.target.value })} placeholder="2500" />
              </Field>
              <Field label="Total group budget (₹)" error={err('totalBudget')} hint={total && people ? `${inr(total / people)} per person. Overrides the per person budget.` : 'Optional. Overrides the per person budget.'}>
                <input className="input" type="number" min={0} value={form.totalBudget} onChange={(e) => set({ totalBudget: e.target.value })} />
              </Field>
            </div>
            <Chips legend="Budget type" multi={false} options={BUDGET_TIERS} value={[form.budgetTier]} onChange={(v) => set({ budgetTier: v[0] })} />
            <p className="text-muted">The plan is costed first and then compared with this budget, so you see any overrun instead of a plan squeezed to fit.</p>
          </>
        )}

        {step === 3 && (
          <>
            <Chips legend="Transportation (choose all you would consider)" options={TRANSPORT_MODES} value={form.transportModes} onChange={(v) => set({ transportModes: v })} />
            <Field label="Accommodation"><Select value={form.accommodationType} onChange={(v) => set({ accommodationType: v })} options={ACCOMMODATION_TYPES} /></Field>
            <div className="grid gap-4 sm:grid-cols-2">
              <Field label="One-way distance (km)" error={err('distanceKm')} hint="Optional, but needed for travel time and transport cost estimates.">
                <input className="input" type="number" min={1} value={form.distanceKm} onChange={(e) => set({ distanceKm: e.target.value })} placeholder="160" />
              </Field>
              <Field label="Meeting point" hint="Optional. Used in invitations."><input className="input" value={form.meetingPoint} onChange={(e) => set({ meetingPoint: e.target.value })} /></Field>
            </div>
          </>
        )}

        {step === 4 && (
          <>
            <Chips legend="Food preference" multi={false} options={FOOD_PREFERENCES} value={[form.foodPreference]} onChange={(v) => set({ foodPreference: v[0] })} />
            <Chips legend="Travel pace" multi={false} options={PACES} value={[form.pace]} onChange={(v) => set({ pace: v[0] })} />
            <Chips legend="Special requirements" options={SPECIAL_REQUIREMENTS} value={form.specialRequirements} onChange={(v) => set({ specialRequirements: v })} />
            <Field label="Additional instructions" hint="Anything the plan must respect: places to include, fasting days, mobility limits.">
              <textarea className="input" rows={3} maxLength={2000} value={form.additionalInstructions} onChange={(e) => set({ additionalInstructions: e.target.value })} />
            </Field>
            <Toggle checked={form.branded} onChange={(v) => set({ branded: v })}>Show {profile?.businessName ?? 'business'} branding on itineraries, quotations and invitations</Toggle>
          </>
        )}

        {step === 5 && (
          <dl className="grid gap-x-6 gap-y-3 sm:grid-cols-2">
            {([
              ['Trip', form.name], ['Type', label(form.tripType)], ['Route', `${form.startLocation} to ${form.destination}`],
              ['Dates', `${fmtDate(form.departureDate)} to ${fmtDate(form.returnDate)} (${days} day${days > 1 ? 's' : ''})`],
              ['Group', `${people} people, ${form.children || 0} children, ${form.seniors || 0} seniors`],
              ['Budget', total ? `${inr(total)} total` : perPerson ? `${inr(perPerson)} per person (${inr(perPerson * people)})` : 'Not set'],
              ['Budget type', label(form.budgetTier)], ['Transport', form.transportModes.map(label).join(', ') || 'No preference'],
              ['Accommodation', label(form.accommodationType)], ['Distance', form.distanceKm ? `${form.distanceKm} km one way` : 'Not entered'],
              ['Food and pace', `${label(form.foodPreference)}, ${label(form.pace).toLowerCase()}`],
              ['Special requirements', form.specialRequirements.map(label).join(', ') || 'None'],
            ] as const).map(([k, v]) => (
              <div key={k}><dt className="text-sm text-muted">{k}</dt><dd className="font-medium">{v}</dd></div>
            ))}
            {form.additionalInstructions && <div className="sm:col-span-2"><dt className="text-sm text-muted">Additional instructions</dt><dd>{form.additionalInstructions}</dd></div>}
          </dl>
        )}

        <div className="flex flex-wrap items-center justify-between gap-2 border-t border-line pt-4">
          <button className="btn" disabled={step === 0 || phase != null} onClick={() => setStep(step - 1)}><ArrowLeft size={16} /> Back</button>
          {step < STEPS.length - 1 ? (
            <button className="btn btn-primary" onClick={next}>Continue <ArrowRight size={16} /></button>
          ) : (
            <div className="flex flex-wrap gap-2">
              <button className="btn" disabled={phase != null} onClick={() => submit(false)}>{editing ? 'Save trip' : 'Save without generating'}</button>
              <button className="btn btn-accent" disabled={phase != null} onClick={() => submit(true)}>
                {phase === 'saving' ? <Loader2 className="animate-spin" size={16} /> : <Check size={16} />} {editing ? 'Save and regenerate plan' : 'Create trip and generate plan'}
              </button>
            </div>
          )}
        </div>
      </div>
    </>
  )
}
