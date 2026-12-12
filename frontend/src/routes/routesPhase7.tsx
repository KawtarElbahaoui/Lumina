import { Route } from 'react-router-dom'
import CorrectionOcr from '../features/documents/CorrectionOcr'
import DocumentDetail from '../features/documents/DocumentDetail'

/** Pages de la phase 7 : a placer dans <Route element={<AppLayout />}>. "/documents" lui-meme est dans main.tsx (pages). */
export const routesPhase7 = (
  <>
    <Route path="/documents/:id" element={<DocumentDetail />} />
    <Route path="/documents/:id/ocr" element={<CorrectionOcr />} />
  </>
)
