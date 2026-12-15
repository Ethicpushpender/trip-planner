// Typed client for the backend REST API. The JWT lives in localStorage and is sent as a Bearer token.

export interface UserInfo { id: number; name: string; email: string }
export interface AiStatus { mode: 'MOCK' | 'LIVE'; provider: string; model?: string; detail: string }

export interface Activity {
  id?: number; timeOfDay: 'MORNING' | 'AFTERNOON' | 'EVENING'; startTime?: string; durationMinutes: number; title: string
  description?: string; type: string; travelTimeFromPrevious?: string; needsConfirmation: boolean; confirmationNote?: string
}
export interface TripDay {
  id?: number; dayNumber: number; date?: string; title?: string; location?: string; mealSuggestions?: string
  accommodationSuggestion?: string; travelNotes?: string; activities: Activity[]
}
export interface Expense {
  id: number; category: string; description: string; basis: string; unitAmount: number; quotedAmount?: number; actualAmount?: number
  status: string; source: string; vendorId?: number; vendorName?: string; notes?: string
}
export interface Transport {
  id: number; vehicleType: string; vehiclesRequired: number; seatsPerVehicle: number; distanceKm?: number; estimatedDuration?: string
  estimatedCost?: number; costBasis?: string; luggageNote?: string; convenienceNote?: string; recommended: boolean; selected: boolean
  source: string; status: string; vendorName?: string; vendorContact?: string; quotedCost?: number; effectiveCost?: number
}
export interface Stay {
  id: number; name: string; stayType?: string; locationHint?: string; roomsRequired: number; sharing?: string; roomCostPerNight?: number
  nights: number; accessibilityNote?: string; distanceNote?: string; recommended: boolean; selected: boolean; source: string; status: string
  vendorName?: string; vendorContact?: string; quotedCost?: number; estimatedTotal?: number; effectiveCost?: number
}
export interface PackingItem { id: number; category: string; name: string; note?: string; packed: boolean; source: string }
export interface Payment { id: number; amount: number; type: 'PAYMENT' | 'REFUND'; method?: string; paidOn: string; note?: string }
export interface Participant {
  id: number; name: string; mobile?: string; email?: string; ageGroup: string; emergencyContact?: string; paymentStatus: string
  confirmed: boolean; amountDue?: number; amountPaid: number; specialRequirements?: string; payments: Payment[]; tripId: number; tripName: string
}
export interface ParticipantStats { total: number; confirmed: number; pending: number; collected: number; due: number; outstanding: number }
export interface Invitation { id: number; style: string; language: string; branded: boolean; message: string; aiMode?: string; edited: boolean; createdAt: string }
export interface Analysis { summary: string; feasibility: string; assumptions: string[]; warnings: string[]; needsConfirmation: string[] }

export interface Trip {
  id: number; name: string; destination: string; startLocation: string; tripType: string; departureDate: string; returnDate: string
  participants: number; children: number; seniors: number; totalBudget?: number; perPersonBudget?: number; budgetTier: string
  contingencyPercent: number; advancePercent: number; transportModes: string[]; accommodationType: string; foodPreference: string; pace: string
  specialRequirements: string[]; additionalInstructions?: string; distanceKm?: number; distanceSource?: string; driveMinutes?: number
  meetingPoint?: string; status: string; branded: boolean; analysis?: Analysis; aiMode?: string; generatedAt?: string
  days: TripDay[]; expenses: Expense[]; transports: Transport[]; accommodations: Stay[]; packingItems: PackingItem[]
  participantList: Participant[]; invitations: Invitation[]; durationDays: number; nights: number; effectiveBudget: number
}
export interface TripSummary {
  id: number; name: string; destination: string; startLocation: string; tripType: string; departureDate: string; returnDate: string
  durationDays: number; participants: number; status: string; budget: number; plannedTotal: number; actualTotal: number
  registered: number; generated: boolean; branded: boolean
}

export interface BudgetLine {
  id: number; category: string; description: string; basis: string; unitAmount: number; estimatedAmount: number; quotedAmount?: number
  plannedAmount: number; actualAmount?: number; status: string; verified: boolean; source: string; vendorId?: number; vendorName?: string; notes?: string
}
export interface BudgetSummary {
  people: number; days: number; lines: BudgetLine[]; byCategory: { category: string; planned: number; actual: number; sharePercent: number }[]
  subtotal: number; contingencyPercent: number; contingencyAmount: number; total: number; perPerson: number; perDay: number
  advancePercent: number; advanceAmount: number; advancePerPerson: number; remainingAmount: number; budget?: number; utilizationPercent?: number
  budgetSet: boolean; withinBudget: boolean; overrunAmount: number; headroomAmount: number; verifiedAmount: number; unverifiedAmount: number; actualTotal: number
}

export interface ScheduleItem { id?: number; startTime?: string; durationMinutes: number; title: string; description?: string; segment?: string }
export interface EventTask { id: number; category: string; title: string; done: boolean }
export interface PlannerEvent {
  id: number; name: string; eventType: string; eventDate: string; startTime?: string; venue: string; attendees: number; durationHours: number
  budget?: number; contingencyPercent: number; advancePercent: number; notes?: string; status: string; branded: boolean; aiMode?: string
  generatedAt?: string; planNotes?: string; schedule: ScheduleItem[]; expenses: Expense[]; checklist: EventTask[]; invitations: Invitation[]
}
export interface EventSummary {
  id: number; name: string; eventType: string; eventDate: string; startTime?: string; venue: string; attendees: number; status: string
  budget?: number; plannedTotal: number; generated: boolean
}
export interface Vendor { id: number; name: string; category?: string; phone?: string; email?: string; notes?: string }
export interface Profile {
  businessName: string; tagline?: string; services: string[]; website?: string; instagram?: string; whatsappNumber?: string; phone?: string
  email?: string; address?: string; logoDataUrl?: string; primaryColor?: string; accentColor?: string; defaultTerms?: string
  invitationFooter?: string; defaultGreeting?: string; defaultAdvancePercent: number; defaultContingencyPercent: number
}
export interface Dashboard {
  totalTrips: number; upcomingTrips: number; completedTrips: number; totalParticipants: number; totalPlannedBudget: number
  totalEstimatedCost: number; totalActualExpenses: number; averageCostPerParticipant: number; totalEvents: number
  recentTrips: TripSummary[]; upcomingEvents: EventSummary[]
  calendar: { kind: 'TRIP' | 'EVENT'; id: number; name: string; start: string; end: string }[]
}
export interface Templates {
  trips: { id: string; name: string; description: string; values: Record<string, any> }[]
  events: { id: string; name: string; description: string; values: Record<string, any> }[]
}

export class ApiError extends Error {
  constructor(public status: number, message: string, public fields?: Record<string, string>) { super(message) }
}

const TOKEN_KEY = 'planner.token'
export const getToken = () => localStorage.getItem(TOKEN_KEY)
export const setToken = (t: string | null) => (t ? localStorage.setItem(TOKEN_KEY, t) : localStorage.removeItem(TOKEN_KEY))

let onUnauthorized: () => void = () => {}
export const setUnauthorizedHandler = (fn: () => void) => { onUnauthorized = fn }

async function request(method: string, path: string, body?: unknown): Promise<Response> {
  const headers: Record<string, string> = {}
  const token = getToken()
  if (token) headers.Authorization = `Bearer ${token}`
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  let res: Response
  try {
    res = await fetch(`/api${path}`, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) })
  } catch {
    throw new ApiError(0, 'Cannot reach the server. Check that the backend is running, then try again.')
  }
  if (res.status === 401 && !path.startsWith('/auth/')) {
    onUnauthorized()
    throw new ApiError(401, 'Your session has ended. Sign in again.')
  }
  if (!res.ok) {
    let message = `Request failed (${res.status}).`
    let fields: Record<string, string> | undefined
    try {
      const data = await res.json()
      if (data.message) message = data.message
      fields = data.fields
    } catch { /* non-JSON error body */ }
    if (res.status === 502 && message.startsWith('Request failed')) message = 'The backend is not reachable. Start it and try again.'
    throw new ApiError(res.status, message, fields)
  }
  return res
}

async function json<T>(method: string, path: string, body?: unknown): Promise<T> {
  const res = await request(method, path, body)
  if (res.status === 204) return undefined as T
  return res.json() as Promise<T>
}

export const api = {
  get: <T>(path: string) => json<T>('GET', path),
  post: <T>(path: string, body?: unknown) => json<T>('POST', path, body),
  put: <T>(path: string, body?: unknown) => json<T>('PUT', path, body),
  del: <T = void>(path: string) => json<T>('DELETE', path),

  /** Downloads a PDF or CSV through an authenticated request and hands it to the browser as a file. */
  async download(path: string) {
    const res = await request('GET', path)
    const blob = await res.blob()
    const disposition = res.headers.get('Content-Disposition') ?? ''
    const name = /filename="?([^";]+)"?/.exec(disposition)?.[1] ?? path.split('/').pop() ?? 'download'
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = name
    document.body.appendChild(a)
    a.click()
    a.remove()
    setTimeout(() => URL.revokeObjectURL(url), 5000)
  },
}

/** The trip fields accepted by POST/PUT /trips, taken from a loaded trip so partial edits can reuse PUT. */
export function tripRequest(t: Trip, overrides: Record<string, unknown> = {}) {
  return {
    name: t.name, destination: t.destination, startLocation: t.startLocation, tripType: t.tripType, departureDate: t.departureDate,
    returnDate: t.returnDate, participants: t.participants, children: t.children, seniors: t.seniors, totalBudget: t.totalBudget ?? null,
    perPersonBudget: t.perPersonBudget ?? null, budgetTier: t.budgetTier, transportModes: t.transportModes, accommodationType: t.accommodationType,
    foodPreference: t.foodPreference, pace: t.pace, specialRequirements: t.specialRequirements, additionalInstructions: t.additionalInstructions ?? null,
    distanceKm: t.distanceKm ?? null, meetingPoint: t.meetingPoint ?? null, status: t.status, branded: t.branded,
    contingencyPercent: t.contingencyPercent, advancePercent: t.advancePercent, ...overrides,
  }
}

export function eventRequest(e: PlannerEvent, overrides: Record<string, unknown> = {}) {
  return {
    name: e.name, eventType: e.eventType, eventDate: e.eventDate, startTime: e.startTime ?? '', venue: e.venue, attendees: e.attendees,
    durationHours: e.durationHours, budget: e.budget ?? null, notes: e.notes ?? null, status: e.status, branded: e.branded,
    contingencyPercent: e.contingencyPercent, advancePercent: e.advancePercent, ...overrides,
  }
}
