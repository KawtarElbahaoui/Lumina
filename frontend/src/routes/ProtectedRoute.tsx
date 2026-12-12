import { Navigate, Outlet } from 'react-router-dom'
import { messageErreur } from '../api/client'
import { useAuth } from '../hooks/useAuth'

export default function ProtectedRoute() {
  const { patiente, chargement, erreur } = useAuth()
  if (chargement) {
    return (
      <div role="status" className="flex min-h-screen items-center justify-center">
        <span className="size-10 animate-spin rounded-full border-4 border-brand-100 border-t-brand-600" />
      </div>
    )
  }
  if (patiente) return <Outlet />
  if (erreur && !String(erreur).includes('401')) return <p className="p-6 text-rose-700">{messageErreur(erreur)}</p>
  return <Navigate to="/bienvenue" replace />
}
