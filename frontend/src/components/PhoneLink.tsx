import { restaurantPhone as defaultPhone, type RestaurantPhone } from '../config';

/**
 * Numéro de téléphone du resto, dans l'en-tête (SPEC FR-47) : pour ceux qui préfèrent commander
 * par téléphone. Se voit comme un bouton cliquable (icône, « Appeler », lien tel:), sans prendre le pas sur l'action principale ; cible ≥ 44 px. Le numéro vient de la configuration.
 */
export function PhoneLink({ phone = defaultPhone }: { phone?: RestaurantPhone }) {
  const { display, href, isExample } = phone;
  return (
    <a
      className="phone"
      href={href}
      aria-label={`Appeler le resto${isExample ? " (numéro d'exemple)" : ''} : ${display}`}
    >
      <svg
        width="16"
        height="16"
        viewBox="0 0 24 24"
        fill="none"
        stroke="currentColor"
        strokeWidth="2"
        aria-hidden="true"
      >
        <path d="M5 4h4l2 5-2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2z" />
      </svg>
      <span className="phone__label">Appeler</span>
      <b>{display}</b>
    </a>
  );
}
