import { suggestionText, type OtherShop } from '../suggest';

interface Props {
  shop: OtherShop;
  onGo: () => void;
  onDismiss: () => void;
}

/** Une phrase neutre de Sami à la caisse, facile à ignorer, jamais bloquante. */
export function SamiSuggestion({ shop, onGo, onDismiss }: Props) {
  const { text, go } = suggestionText[shop];
  return (
    <div className="sami-suggest" role="status">
      <span className="sami-suggest__who">Sami</span>
      <span className="sami-suggest__text">{text}</span>
      <button type="button" className="sami-suggest__go" onClick={onGo}>{go}</button>
      <button type="button" className="sami-suggest__no" onClick={onDismiss}>Non merci</button>
    </div>
  );
}
