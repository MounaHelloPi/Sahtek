import { useState } from 'react';
import { MAP_URL, locate, type Position } from '../location';

interface Props {
  address: string;
  phone: string;
  position: Position | null;
  needsPlace: boolean;
  needsPhone: boolean;
  onAddress: (address: string) => void;
  onPhone: (phone: string) => void;
  onPosition: (position: Position | null) => void;
}

const REASONS = {
  unsupported: 'Ton navigateur ne donne pas la position. Écris ton adresse.',
  denied: 'Position refusée. Pas de souci : écris ton adresse.',
  unavailable: 'Position introuvable pour l’instant. Écris ton adresse.',
} as const;

/**
 * Où livrer et comment te joindre (livraison seulement). On ne demande que le nécessaire : une adresse ou ta
 * position, et un numéro à 8 chiffres pour que le livreur t'appelle. La position n'est demandée qu'au clic.
 * Aucune de ces données n'est gardée dans le navigateur (démo : données simulées, aucune commande réelle).
 */
export function CaisseContact({ address, phone, position, needsPlace, needsPhone, onAddress, onPhone, onPosition }: Props) {
  const [message, setMessage] = useState('');
  const [busy, setBusy] = useState(false);

  const share = async () => {
    setBusy(true);
    setMessage('');
    const result = await locate();
    setBusy(false);
    if (result.ok) {
      onPosition(result.position);
      setMessage('Position ajoutée. Elle ne sert qu’à cette commande ; seule la zone approximative est gardée.');
    } else {
      setMessage(REASONS[result.reason]);
    }
  };

  return (
    <>
      <label className="field">
        Où livrer ?
        <input
          value={address}
          maxLength={80}
          placeholder="Bureau, étage, rue…"
          aria-invalid={needsPlace}
          aria-describedby={needsPlace ? 'address-hint' : undefined}
          onChange={(e) => onAddress(e.target.value)}
        />
      </label>
      <div className="locate">
        {position ? (
          <button type="button" className="ghost-button" onClick={() => { onPosition(null); setMessage(''); }}>
            Retirer ma position
          </button>
        ) : (
          <button type="button" className="ghost-button" disabled={busy} onClick={() => void share()}>
            {busy ? 'Recherche de ta position…' : 'Utiliser ma position'}
          </button>
        )}
        <a className="ghost-button" href={MAP_URL} target="_blank" rel="noopener noreferrer">
          Ouvrir une carte (nouvel onglet)
        </a>
      </div>
      <span className="pay__hint" role="status">{message}</span>
      <label className="field">
        Ton téléphone (le livreur t’appelle)
        <input
          type="tel"
          inputMode="tel"
          autoComplete="tel"
          value={phone}
          maxLength={20}
          placeholder="20 123 456"
          aria-invalid={needsPhone}
          aria-describedby={needsPhone ? 'phone-hint' : undefined}
          onChange={(e) => onPhone(e.target.value)}
        />
      </label>
      {needsPlace && (
        <span id="address-hint" className="pay__hint">Indique où livrer (adresse ou position) pour payer.</span>
      )}
      {needsPhone && (
        <span id="phone-hint" className="pay__hint">Indique un numéro à 8 chiffres pour payer (ex. 20 123 456).</span>
      )}
    </>
  );
}
