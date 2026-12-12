import { Route } from 'react-router-dom'
import Notifications from '../features/notifications/Notifications'
import RappelsMedicaments from '../features/rappels/RappelsMedicaments'

/** Pages de la phase 8 : a placer dans <Route element={<AppLayout />}>. "/recommandations" est dans main.tsx (pages). */
export const routesPhase8 = (
  <>
    <Route path="/notifications" element={<Notifications />} />
    <Route path="/rappels-medicaments" element={<RappelsMedicaments />} />
  </>
)
