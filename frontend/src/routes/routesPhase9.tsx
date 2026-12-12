import { Route } from 'react-router-dom'
import HistoriqueSymptomes from '../features/suivi/HistoriqueSymptomes'

/** Pages de la phase 9 : a placer dans <Route element={<AppLayout />}>. */
export const routesPhase9 = (
  <>
    <Route path="/suivi/historique" element={<HistoriqueSymptomes />} />
  </>
)
