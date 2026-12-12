import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { Fragment, StrictMode, type ReactNode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import Connexion from './features/auth/Connexion'
import Inscription from './features/auth/Inscription'
import Accueil from './features/accueil/Accueil'
import EmailEnvoye from './features/auth/EmailEnvoye'
import VerifierEmail from './features/auth/VerifierEmail'
import { espaces } from './features/espaces/liste'
import PageVide from './features/espaces/PageVide'
import AppLayout from './layouts/AppLayout'
import AuthLayout from './layouts/AuthLayout'
import ProtectedRoute from './routes/ProtectedRoute'
import { routesPhase6 } from './routes/routesPhase6'
import { routesPhase7 } from './routes/routesPhase7'
import { routesPhase8 } from './routes/routesPhase8'
import { routesPhase9 } from './routes/routesPhase9'
import MesRecommandations from './features/recommandations/MesRecommandations'
import MesDocuments from './features/documents/MesDocuments'
import MesConsultations from './features/consultations/MesConsultations'
import VueEnsemble from './features/dashboard/VueEnsemble'
import Parametres from './features/parametres/Parametres'
import MonParcours from './features/parcours/MonParcours'
import MonSuivi from './features/suivi/MonSuivi'
import './i18n'
import './index.css'

const cache = new QueryClient()

const pages: Record<string, ReactNode> = {
  '/': <VueEnsemble />,
  '/suivi': <MonSuivi />,
  '/parcours': <MonParcours />,
  '/consultations': <MesConsultations />,
  '/documents': <MesDocuments />,
  '/recommandations': <MesRecommandations />,
  '/parametres': <Parametres />,
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={cache}>
      <BrowserRouter>
        <Routes>
          <Route path="/bienvenue" element={<Accueil />} />
          <Route element={<AuthLayout />}>
            <Route path="/connexion" element={<Connexion />} />
            <Route path="/inscription" element={<Inscription />} />
            <Route path="/email-envoye" element={<EmailEnvoye />} />
            <Route path="/verifier-email" element={<VerifierEmail />} />
          </Route>
          <Route element={<ProtectedRoute />}>
            <Route element={<AppLayout />}>
              {espaces.map((e) => <Route key={e.chemin} path={e.chemin} element={<Fragment key={e.chemin}>{pages[e.chemin] ?? <PageVide titre={e.titre} Icone={e.Icone} />}</Fragment>} />)}
              {routesPhase6}
              {routesPhase7}
              {routesPhase8}
              {routesPhase9}
            </Route>
          </Route>
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </BrowserRouter>
    </QueryClientProvider>
  </StrictMode>,
)
