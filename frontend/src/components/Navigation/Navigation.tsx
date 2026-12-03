import { BarChart3, Building2, DoorOpen, Home, MapPinned, Settings, Tv, Users } from 'lucide-react'
import { NavLink } from 'react-router-dom'
import { useContext, useState } from 'react'
import { formatApiError } from '../../API/client'
import { AuthContext } from '../../auth/authContext'
import { useAdminMode } from '../../auth/useAdminMode'
import type { PermissionCode } from '../../types/permission'
import { Logo } from './Logo'
import './Navigation.css'

interface NavItem {
  label: string
  path: string
  icon: typeof Home
}

const userItems: NavItem[] = [
  { label: 'Übersicht', path: '/', icon: Home },
  { label: 'Räume', path: '/rooms', icon: DoorOpen },
]

const personalSettingsItem: NavItem = { label: 'Persönliche Einstellungen', path: '/settings', icon: Settings }

const adminItems: (NavItem & { rights?: PermissionCode[]; adminOnly?: boolean })[] = [
  { label: 'Standorte', path: '/admin/locations', icon: Building2,
    rights: ['BUILDING_MANAGE', 'FLOOR_MANAGE', 'EQUIPMENT_TYPE_MANAGE'] },
  { label: 'Karten', path: '/admin/maps', icon: MapPinned,
    rights: ['MAP_MANAGE', 'ROOM_PLACEMENT_MANAGE', 'CONNECTION_MANAGE'] },
  { label: 'Belegung', path: '/admin/occupancy', icon: Users, rights: ['STATISTICS_READ'] },
  { label: 'Statistiken', path: '/admin/statistics', icon: BarChart3, rights: ['STATISTICS_READ'] },
  { label: 'Benutzerrollen', path: '/admin/users', icon: Users, adminOnly: true },
  { label: 'Displays', path: '/admin/displays', icon: Tv, adminOnly: true },
  { label: 'Etagen-Displays', path: '/admin/floor-displays', icon: Tv, adminOnly: true },
  { label: 'Systemeinstellungen', path: '/admin/settings', icon: Settings, adminOnly: true },
]

function Item({ label, path, icon: Icon }: NavItem) {
  return (
    <li>
      <NavLink to={path} end={path === '/'} className="nav-link">
        <Icon className="nav-icon" size={18} aria-hidden="true" />
        <span className="nav-label">{label}</span>
      </NavLink>
    </li>
  )
}

export function Navigation() {
  const auth = useContext(AuthContext)
  const { admin, adminMode, canUseAdminMode, permissions, setMode } = useAdminMode(auth?.state === 'authenticated')
  const [error, setError] = useState<string>()

  function toggle(enabled: boolean) {
    setError(undefined)
    setMode(enabled).catch((err: unknown) => setError(formatApiError(err)))
  }

  return (
    <nav className={adminMode ? 'nav nav-admin' : 'nav'} aria-label="Hauptnavigation">
      <div className="nav-inner">
      <Logo />
      <ul className="nav-list">
        {permissions.includes('READ') && userItems.map((item) => <Item key={item.path} {...item} />)}
        {adminMode && adminItems.filter(item => item.adminOnly ? admin
          : item.rights?.some(right => permissions.includes(right))).map((item) => <Item key={item.path} {...item} />)}
        <Item {...personalSettingsItem} />
      </ul>
      <ul className="nav-list nav-end">
        {canUseAdminMode && (
          <li className="nav-admin-mode">
            <button type="button" aria-pressed={adminMode} onClick={() => toggle(!adminMode)}>
              {adminMode ? 'Administrationsmodus beenden' : 'Administrationsmodus'}
            </button>
            {error && <span role="alert">{error}</span>}
          </li>
        )}
      </ul>
      </div>
    </nav>
  )
}

export default Navigation
