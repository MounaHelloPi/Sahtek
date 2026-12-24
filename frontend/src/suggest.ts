/**
 * Suggestion de Sami à la caisse : passer aussi par l'autre vitrine. Règles pures, sans LLM.
 * Elle n'existe que si le chariot ne contient que d'un côté ; jamais si les deux sont déjà là.
 */
export type OtherShop = 'frais' | 'cuites';

export function otherShopSuggestion(filledBoxes: number, sachets: number): OtherShop | null {
  if (filledBoxes > 0 && sachets === 0) return 'frais';
  if (sachets > 0 && filledBoxes === 0) return 'cuites';
  return null;
}

export const suggestionText: Record<OtherShop, { text: string; go: string }> = {
  frais: { text: 'Au fait, il y a aussi le rayon frais (repas prêts à cuire), si l’envie te prend.', go: 'Voir le rayon frais' },
  cuites: { text: 'Au fait, il y a aussi les portions cuites, si l’envie te prend.', go: 'Voir les portions cuites' },
};
