import { cleJour } from './format'

export type Periode = { mode: '7' | '30' | '90' | 'perso'; du: string; au: string }

/** Bornes (jours inclus, AAAA-MM-JJ) d'une periode choisie. */
export function bornes(p: Periode): { du: string; au: string } {
  if (p.mode === 'perso') return { du: p.du, au: p.au }
  const fin = new Date()
  const debut = new Date()
  debut.setDate(fin.getDate() - (Number(p.mode) - 1))
  return { du: cleJour(debut), au: cleJour(fin) }
}

export const periodeInitiale = (): Periode => ({ mode: '7', du: '', au: '' })
