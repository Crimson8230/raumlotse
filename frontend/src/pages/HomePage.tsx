import { useAuth } from '../auth/useAuth'
import { useCurrentRoles } from '../auth/useCurrentRoles'
import { MyUpcomingReservations } from '../components/MyUpcomingReservations/MyUpcomingReservations'
import './HomePage.css'

function HomePage() {
  const auth = useAuth()
  const current = useCurrentRoles(auth.state === 'authenticated')

  return (
    <main id="inhalt">
      <h1>Übersicht</h1>

      {auth.state === 'authenticated' && !current.loading && !current.failed && current.permissions.length === 0 &&
        <p role="status">Für dieses Konto sind derzeit keine Funktionen freigegeben.</p>}
      {auth.state === 'authenticated' && current.permissions.includes('READ') && <MyUpcomingReservations />}
    </main>
  )
}

export default HomePage
