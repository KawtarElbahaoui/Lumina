import i18n from 'i18next'
import { initReactI18next } from 'react-i18next'
import ar from './ar.json'
import fr from './fr.json'
import ar6 from './phase6.ar.json'
import fr6 from './phase6.fr.json'
import ar7 from './phase7.ar.json'
import fr7 from './phase7.fr.json'
import ar8 from './phase8.ar.json'
import fr8 from './phase8.fr.json'
import ar10 from './compte10.ar.json'
import fr10 from './compte10.fr.json'
import ar11 from './ux11.ar.json'
import ar14 from './ux14.ar.json'
import fr11 from './ux11.fr.json'
import fr14 from './ux14.fr.json'
import arAcc from './accueil.ar.json'
import frAcc from './accueil.fr.json'
import arAn from './analyse.ar.json'
import frAn from './analyse.fr.json'
import ar9 from './suivi9.ar.json'
import fr9 from './suivi9.fr.json'

// La darija (ary) utilise pour l'instant les textes arabes
i18n.use(initReactI18next).init({
  resources: { fr: { translation: { ...fr, ...fr6, ...fr7, ...fr8, ...fr9, ...fr10, ...fr11, ...fr14, ...frAcc, ...frAn } }, ar: { translation: { ...ar, ...ar6, ...ar7, ...ar8, ...ar9, ...ar10, ...ar11, ...ar14, ...arAcc, ...arAn } } },
  lng: 'fr',
  fallbackLng: { ary: ['ar'], default: ['fr'] },
})

// Sens de lecture : de droite a gauche pour l'arabe et la darija
i18n.on('languageChanged', (langue) => {
  document.documentElement.lang = langue
  document.documentElement.dir = langue.startsWith('ar') ? 'rtl' : 'ltr'
})

export default i18n

export const formatDate = (valeur: string, avecHeure = false) =>
  new Intl.DateTimeFormat(i18n.language.startsWith('ar') ? 'ar-MA' : 'fr-FR',
    avecHeure ? { dateStyle: 'medium', timeStyle: 'short' } : { dateStyle: 'medium' })
    .format(new Date(valeur.length === 10 ? `${valeur}T00:00` : valeur))
