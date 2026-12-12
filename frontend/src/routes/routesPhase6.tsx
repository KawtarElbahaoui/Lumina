import { Route } from 'react-router-dom'
import CarteCorporelle from '../features/carte/CarteCorporelle'
import ConsultationDetail from '../features/consultations/ConsultationDetail'
import ResumePdf from '../features/resume/ResumePdf'
import JournalVocal from '../features/vocal/JournalVocal'

/** Pages de la phase 6 : a placer dans <Route element={<AppLayout />}>. */
export const routesPhase6 = (
  <>
    <Route path="/suivi/vocal" element={<JournalVocal />} />
    <Route path="/suivi/carte" element={<CarteCorporelle />} />
    <Route path="/consultations/:rdvId" element={<ConsultationDetail />} />
    <Route path="/documents/resume" element={<ResumePdf />} />
  </>
)
