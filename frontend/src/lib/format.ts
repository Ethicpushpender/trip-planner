import type { Trip } from './api'

const INR = new Intl.NumberFormat('en-IN', { maximumFractionDigits: 0 })

/** ₹62,500 with Indian digit grouping. */
export const inr = (n: number | null | undefined) => (n == null || Number.isNaN(n) ? '—' : `₹${INR.format(Math.round(n))}`)

export function fmtDate(iso?: string | null, withYear = true) {
  if (!iso) return ''
  const d = new Date(`${iso.slice(0, 10)}T00:00:00`)
  if (Number.isNaN(d.getTime())) return iso
  return d.toLocaleDateString('en-IN', { weekday: 'short', day: 'numeric', month: 'short', ...(withYear ? { year: 'numeric' } : {}) })
}

const SPECIAL: Record<string, string> = {
  ASHRAM_DHARAMSHALA: 'Ashram / Dharamshala', NONE: 'No accommodation required', JAIN: 'Jain food', GENERAL: 'General food',
  PACKED: 'Packed schedule', PER_PERSON_PER_DAY: 'Per person per day', WHEELCHAIR_ACCESSIBLE: 'Wheelchair accessibility',
  ELDERLY_FRIENDLY: 'Elderly-friendly', CHILD_FRIENDLY: 'Child-friendly', TEMPO_TRAVELLER: 'Tempo Traveller', SELF_DRIVE: 'Self drive',
  FRIENDS_GROUP_TRIP: 'Friends group trip', CHECK_IN: 'Check-in', CHECK_OUT: 'Check-out',
}

/** SPIRITUAL_TOUR -> "Spiritual tour". */
export function label(value?: string | null) {
  if (!value) return ''
  if (SPECIAL[value]) return SPECIAL[value]
  const s = value.replace(/_/g, ' ').toLowerCase()
  return s.charAt(0).toUpperCase() + s.slice(1)
}

export function minutes(m: number) {
  if (!m || m <= 0) return ''
  if (m < 60) return `${m} min`
  return `${Math.floor(m / 60)} h${m % 60 ? ` ${m % 60} min` : ''}`
}

/** Inclusive day count between two ISO dates; 0 if either is missing or the range is reversed. */
export function daysBetween(start?: string, end?: string) {
  if (!start || !end) return 0
  const diff = Math.round((Date.parse(`${end}T00:00:00Z`) - Date.parse(`${start}T00:00:00Z`)) / 86400000)
  return diff < 0 ? 0 : diff + 1
}

export function addDays(iso: string, days: number) {
  const d = new Date(`${iso}T00:00:00Z`)
  d.setUTCDate(d.getUTCDate() + days)
  return d.toISOString().slice(0, 10)
}

/**
 * WhatsApp click-to-chat link with a URL-encoded message. With a phone number it opens that chat;
 * without one WhatsApp asks the user to pick a chat or group. Nothing is sent automatically.
 */
export function whatsappUrl(message: string, phone?: string | null) {
  const digits = (phone ?? '').replace(/\D/g, '')
  return `https://wa.me/${digits}?text=${encodeURIComponent(message)}`
}

/** Plain-text itinerary for copying or sharing on WhatsApp. */
export function itineraryText(trip: Trip) {
  const lines: string[] = [`*${trip.name}*`, `${trip.startLocation} to ${trip.destination}`, `${fmtDate(trip.departureDate)} to ${fmtDate(trip.returnDate)} (${trip.durationDays} day${trip.durationDays > 1 ? 's' : ''})`, '']
  for (const day of trip.days) {
    lines.push(`*Day ${day.dayNumber}${day.date ? ` | ${fmtDate(day.date, false)}` : ''}${day.title ? ` | ${day.title}` : ''}*`)
    for (const a of day.activities) {
      lines.push(`${a.startTime ? `${a.startTime} ` : ''}${a.title}${a.needsConfirmation ? ' (to be confirmed)' : ''}`)
    }
    lines.push('')
  }
  lines.push('Timings are indicative and will be confirmed before departure.')
  return lines.join('\n')
}

export const packedPercent = (items: { packed: boolean }[]) => (items.length === 0 ? 0 : Math.round((items.filter((i) => i.packed).length / items.length) * 100))

/** "" -> null, "12.5" -> 12.5; used for optional number inputs. */
export function numOrNull(v: string | number | null | undefined) {
  if (v === '' || v == null) return null
  const n = Number(v)
  return Number.isFinite(n) ? n : null
}
