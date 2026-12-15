import { Building2, CalendarHeart, FileStack, FlaskConical, IndianRupee, LayoutDashboard, Map, Menu, PlusCircle, Settings, Users, X } from 'lucide-react'
import { useState, type ReactNode } from 'react'
import { NavLink, useLocation } from 'react-router-dom'
import { useSession } from '../lib/session'

const NAV = [
  { to: '/', label: 'Dashboard', icon: LayoutDashboard, end: true },
  { to: '/trips/new', label: 'Create Trip', icon: PlusCircle },
  { to: '/trips', label: 'My Trips', icon: Map, end: true },
  { to: '/events', label: 'Event Planner', icon: CalendarHeart },
  { to: '/participants', label: 'Participants', icon: Users },
  { to: '/budget', label: 'Budget & Expenses', icon: IndianRupee },
  { to: '/templates', label: 'Templates', icon: FileStack },
  { to: '/profile', label: 'Business Profile', icon: Building2 },
  { to: '/settings', label: 'Settings', icon: Settings },
]
// The four destinations that fit a phone's bottom bar; the rest live behind "More".
const BOTTOM = [NAV[0], NAV[2], NAV[1], NAV[3]]

function NavItems({ onNavigate }: { onNavigate?: () => void }) {
  return (
    <nav className="flex flex-col gap-0.5" aria-label="Main">
      {NAV.map(({ to, label, icon: Icon, end }) => (
        <NavLink key={to} to={to} end={end} onClick={onNavigate}
          className={({ isActive }) => `flex items-center gap-3 rounded-md px-3 py-2.5 text-[15px] font-medium ${isActive ? 'bg-accent text-accent-ink' : 'text-white/85 hover:bg-white/10'}`}>
          <Icon size={18} /> {label}
        </NavLink>
      ))}
    </nav>
  )
}

export function Layout({ children }: { children: ReactNode }) {
  const { user, ai } = useSession()
  const [menuOpen, setMenuOpen] = useState(false)
  const location = useLocation()

  return (
    <div className="min-h-screen md:grid md:grid-cols-[248px_1fr]">
      {/* Sidebar: the same deep peacock in both themes, so the app has one constant landmark. */}
      <aside className="no-print sticky top-0 hidden h-screen flex-col gap-6 overflow-y-auto bg-[#12343b] p-4 md:flex">
        <Brand />
        <NavItems />
        <p className="mt-auto truncate px-3 text-sm text-white/60" title={user?.email}>{user?.name}</p>
      </aside>

      <div className="min-w-0">
        <header className="no-print sticky top-0 z-30 flex items-center justify-between bg-[#12343b] px-4 py-3 md:hidden">
          <Brand />
          <button className="rounded-md p-2 text-white" onClick={() => setMenuOpen(true)} aria-label="Open menu"><Menu size={22} /></button>
        </header>

        {ai?.mode === 'MOCK' && (
          <div className="no-print flex items-start gap-2 border-b border-line bg-warn-soft px-4 py-2 text-sm text-warn-ink md:px-8" role="status">
            <FlaskConical size={16} className="mt-0.5 shrink-0" />
            <span><strong>Mock development mode.</strong> No AI provider is configured, so plans are rule-based templates with no destination knowledge. See Settings to connect one.</span>
          </div>
        )}

        <main key={location.pathname} className="mx-auto max-w-6xl px-4 pb-28 pt-6 md:px-8 md:pb-12">{children}</main>
      </div>

      <nav className="no-print fixed inset-x-0 bottom-0 z-30 grid grid-cols-5 border-t border-line bg-surface md:hidden" aria-label="Quick">
        {BOTTOM.map(({ to, label, icon: Icon, end }) => (
          <NavLink key={to} to={to} end={end}
            className={({ isActive }) => `flex flex-col items-center gap-0.5 px-1 py-2 text-xs font-medium ${isActive ? 'text-brand' : 'text-muted'}`}>
            <Icon size={20} /> {label.replace('Event Planner', 'Events').replace('Create Trip', 'New trip').replace('My Trips', 'Trips').replace('Dashboard', 'Home')}
          </NavLink>
        ))}
        <button className="flex flex-col items-center gap-0.5 px-1 py-2 text-xs font-medium text-muted" onClick={() => setMenuOpen(true)}>
          <Menu size={20} /> More
        </button>
      </nav>

      {menuOpen && (
        <div className="fixed inset-0 z-40 bg-black/50 md:hidden" onClick={() => setMenuOpen(false)}>
          <div className="ml-auto flex h-full w-72 flex-col gap-5 overflow-y-auto bg-[#12343b] p-4" onClick={(e) => e.stopPropagation()}>
            <div className="flex items-center justify-between">
              <Brand />
              <button className="rounded-md p-2 text-white" onClick={() => setMenuOpen(false)} aria-label="Close menu"><X size={22} /></button>
            </div>
            <NavItems onNavigate={() => setMenuOpen(false)} />
          </div>
        </div>
      )}
    </div>
  )
}

function Brand() {
  return (
    <div className="px-1 text-white">
      <p className="font-display text-[26px] leading-none">Anand<span className="text-[#f2a007]">Utsav</span></p>
      <p className="mt-1 text-xs text-white/60">Group trip and event planner</p>
    </div>
  )
}
