import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import { Layout } from './components/Layout'
import { ToastProvider } from './components/ui'
import './index.css'
import { SessionProvider, useSession } from './lib/session'
import { AuthPage } from './pages/Auth'
import { BudgetPage } from './pages/Budget'
import { DashboardPage } from './pages/Dashboard'
import { EventDetailPage } from './pages/EventDetail'
import { EventsPage } from './pages/Events'
import { ParticipantsPage } from './pages/Participants'
import { ProfilePage } from './pages/Profile'
import { SettingsPage } from './pages/Settings'
import { TemplatesPage } from './pages/Templates'
import { TripDetailPage } from './pages/TripDetail'
import { TripsPage } from './pages/Trips'
import { TripWizardPage } from './pages/TripWizard'


function App() {
  const { user } = useSession()
  if (!user) return <AuthPage />
  return (
    <Layout>
      <Routes>
        <Route path="/" element={<DashboardPage />} />
        <Route path="/trips" element={<TripsPage />} />
        <Route path="/trips/new" element={<TripWizardPage />} />
        <Route path="/trips/:id" element={<TripDetailPage />} />
        <Route path="/trips/:id/edit" element={<TripWizardPage />} />
        <Route path="/events" element={<EventsPage />} />
        <Route path="/events/:id" element={<EventDetailPage />} />
        <Route path="/participants" element={<ParticipantsPage />} />
        <Route path="/budget" element={<BudgetPage />} />
        <Route path="/templates" element={<TemplatesPage />} />
        <Route path="/profile" element={<ProfilePage />} />
        <Route path="/settings" element={<SettingsPage />} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </Layout>
  )
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <BrowserRouter>
      <ToastProvider>
        <SessionProvider>
          <App />
        </SessionProvider>
      </ToastProvider>
    </BrowserRouter>
  </StrictMode>,
)
