import { Navigate, Route, Routes, useParams } from 'react-router-dom'
import { AuthProvider } from './auth/AuthProvider'
import { AppearanceProvider } from './auth/AppearanceProvider'
import { RequireAuth } from './auth/RequireAuth'
import LoginPage from './pages/LoginPage'
import HomePage from './pages/HomePage'
import LocationCatalogPage from './pages/LocationCatalogPage'
import RoomListPage from './pages/RoomListPage'
import RoomFormPage from './pages/RoomFormPage'
import RoomDetailPage from './pages/RoomDetailPage'
import RoomDisplayPage from './pages/RoomDisplayPage'
import DoorSignPage from './pages/DoorSignPage'
import FloorDisplayPage from './pages/FloorDisplayPage'
import FloorDisplaysAdminPage from './pages/FloorDisplaysAdminPage'
import { RequireAdminMode } from './auth/RequireAdminMode'
import UserRoleListPage from './pages/UserRoleListPage'
import UserRolePage from './pages/UserRolePage'
import RoomDeviceControlPage from './pages/RoomDeviceControlPage'
import CheckInPage from './pages/CheckInPage'
import MapPage from './pages/MapPage'
import AdminStatisticsPage from './pages/AdminStatisticsPage'
import AdminOccupancyPage from './pages/AdminOccupancyPage'
import RolePermissionPage from './pages/RolePermissionPage'
import { RequireRoleManagement } from './auth/RequireRoleManagement'
import { RequirePermission } from './auth/RequirePermission'
import HelpPage from './pages/HelpPage'
import { Navigation } from './components/Navigation/Navigation'
import { useAuth } from './auth/useAuth'
import AdminSettingsPage from './pages/AdminSettingsPage'
import DisplayDevicesPage from './pages/DisplayDevicesPage'
import PersonalSettingsPage from './pages/PersonalSettingsPage'

function RoomDevicesRedirect() {
  const { roomId } = useParams<{ roomId: string }>()
  return <Navigate to={`/rooms/${roomId}/devices`} replace />
}

function RoomEditRedirect() {
  const { roomId } = useParams()
  return <Navigate to={`/admin/rooms/${roomId}/edit`} replace />
}

function MapRedirect() {
  const { mapId } = useParams()
  return <Navigate to={`/admin/maps/${mapId}`} replace />
}

/**
 * Two address spaces (feature 013): everything outside `/admin` is the user view for any signed-in user,
 * everything under `/admin` is administration and requires administration mode.
 */
function HelpRoute() {
  const { state } = useAuth()
  return <HelpPage navigation={state === 'authenticated' ? <Navigation /> : undefined} />
}

function App() {
  return (
    <AuthProvider>
      <AppearanceProvider>
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route path="/hilfe" element={<HelpRoute />} />
        {/* Feature 026: kiosk browsers show a door sign by display token (URL fragment), without a session. */}
        <Route path="/display/sign" element={<DoorSignPage />} />
        {/* Feature 027: floor overview for a normal screen, same token mechanism. */}
        <Route path="/display/floor" element={<FloorDisplayPage />} />

        <Route element={<RequireAuth />}>
          <Route path="/" element={<HomePage />} />
          <Route path="/settings" element={<PersonalSettingsPage />} />
          <Route element={<RequirePermission any={['READ']} />}>
            <Route path="/rooms" element={<RoomListPage />} />
            <Route path="/rooms/:roomId" element={<RoomDetailPage />} />
            <Route path="/rooms/:roomId/display" element={<RoomDisplayPage />} />
            <Route path="/rooms/:roomId/devices" element={<RoomDeviceControlPage />} />
            <Route path="/rooms/:roomId/control" element={<RoomDevicesRedirect />} />
          </Route>
          <Route path="/rooms/:roomId/check-in" element={<CheckInPage />} />

          <Route path="/admin" element={<RequireAdminMode />}>
            <Route element={<RequirePermission any={['BUILDING_MANAGE', 'FLOOR_MANAGE', 'EQUIPMENT_TYPE_MANAGE']} />}>
              <Route path="locations" element={<LocationCatalogPage />} />
            </Route>
            <Route element={<RequirePermission any={['MAP_MANAGE', 'ROOM_PLACEMENT_MANAGE', 'CONNECTION_MANAGE']} />}>
              <Route path="maps" element={<MapPage editable />} />
              <Route path="maps/:mapId" element={<MapPage editable />} />
            </Route>
            <Route element={<RequirePermission any={['ROOM_MANAGE']} />}>
              <Route path="rooms/new" element={<RoomFormPage />} />
              <Route path="rooms/:roomId/edit" element={<RoomFormPage />} />
            </Route>
            <Route element={<RequirePermission any={['STATISTICS_READ']} />}>
              <Route path="occupancy" element={<AdminOccupancyPage />} />
              <Route path="statistics" element={<AdminStatisticsPage />} />
            </Route>
            <Route element={<RequireRoleManagement />}>
              <Route path="users" element={<UserRoleListPage />} />
              <Route path="users/:userId/roles" element={<UserRolePage />} />
              <Route path="roles" element={<RolePermissionPage />} />
            </Route>
            <Route path="settings" element={<AdminSettingsPage />} />
            <Route path="displays" element={<DisplayDevicesPage />} />
            <Route path="floor-displays" element={<FloorDisplaysAdminPage />} />
          </Route>

          {/* Addresses before feature 013 */}
          <Route path="/locations" element={<Navigate to="/admin/locations" replace />} />
          <Route path="/rooms/new" element={<Navigate to="/admin/rooms/new" replace />} />
          <Route path="/rooms/:roomId/edit" element={<RoomEditRedirect />} />
          <Route path="/maps" element={<Navigate to="/admin/maps" replace />} />
          <Route path="/maps/:mapId" element={<MapRedirect />} />
        </Route>
      </Routes>
      </AppearanceProvider>
    </AuthProvider>
  )
}

export default App
