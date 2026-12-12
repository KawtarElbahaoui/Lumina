import { Activity, CalendarDays, FileText, HeartHandshake, Home, Route, Settings } from 'lucide-react'

export const espaces = [
  { chemin: '/', titre: 'm_accueil', Icone: Home },
  { chemin: '/suivi', titre: 'm_suivi', Icone: Activity },
  { chemin: '/parcours', titre: 'm_parcours', Icone: Route },
  { chemin: '/consultations', titre: 'm_consultations', Icone: CalendarDays },
  { chemin: '/documents', titre: 'm_documents', Icone: FileText },
  { chemin: '/recommandations', titre: 'm_recommandations', Icone: HeartHandshake },
  { chemin: '/parametres', titre: 'm_parametres', Icone: Settings },
]
