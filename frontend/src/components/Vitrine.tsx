import { useCallback, useEffect, useMemo, useState } from 'react';
import { fetchCatalog } from '../api';
import { ALL, tabs, visiblePortions, type Portion } from '../catalog';
import { PortionCard } from './PortionCard';

type Load = { state: 'loading' } | { state: 'error' } | { state: 'ready'; portions: Portion[] };

/**
 * Vitrine (FR-2) : onglets par catégorie, recherche, cartes. Le plateau n'est ici qu'un compteur
 * par portion ; les boîtes (FR-31, FR-46) viennent à l'étape suivante.
 */
export function Vitrine() {
  const [load, setLoad] = useState<Load>({ state: 'loading' });
  const [tab, setTab] = useState(ALL);
  const [query, setQuery] = useState('');
  const [tray, setTray] = useState<Record<string, number>>({});
  const [announce, setAnnounce] = useState('');
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    fetchCatalog(controller.signal)
      .then((portions) => setLoad({ state: 'ready', portions }))
      .catch((error: unknown) => {
        if (!controller.signal.aborted) {
          console.error(error);
          setLoad({ state: 'error' });
        }
      });
    return () => controller.abort();
  }, [attempt]);

  const retry = useCallback(() => {
    setLoad({ state: 'loading' });
    setAttempt((n) => n + 1);
  }, []);

  const add = useCallback(
    (portion: Portion) => {
      const n = (tray[portion.id] ?? 0) + 1;
      setTray({ ...tray, [portion.id]: n });
      setAnnounce(`${portion.name} ajouté au plateau (${n}).`);
    },
    [tray],
  );

  const portions = load.state === 'ready' ? load.portions : [];
  const tabList = useMemo(() => tabs(portions), [portions]);
  const shown = useMemo(() => visiblePortions(portions, tab, query), [portions, tab, query]);
  const searching = query.trim() !== '';

  return (
    <section className="vitrine" aria-labelledby="vitrine-title">
      <h2 id="vitrine-title" className="visually-hidden">
        La vitrine
      </h2>
      {load.state === 'ready' && (
        <div className="vitrine__bar">
          <div className="tabs" role="group" aria-label="Catégories">
            {tabList.map((t) => {
              const on = !searching && t.key === tab;
              return (
                <button
                  key={t.key}
                  type="button"
                  className="tab"
                  aria-pressed={on}
                  onClick={() => {
                    setTab(t.key);
                    setQuery('');
                  }}
                >
                  {t.label} <span className="tab__count">{t.count}</span>
                </button>
              );
            })}
          </div>
          <div className="search">
            <svg
              width="16"
              height="16"
              viewBox="0 0 24 24"
              fill="none"
              stroke="#4A5A73"
              strokeWidth="2.4"
              strokeLinecap="round"
              aria-hidden="true"
            >
              <circle cx="11" cy="11" r="7" />
              <path d="M20 20 L16 16" />
            </svg>
            <input
              type="search"
              aria-label="Chercher une portion"
              placeholder="Chercher une portion"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
            />
          </div>
        </div>
      )}

      {load.state === 'loading' && (
        <p className="vitrine__message" role="status">
          La vitrine se prépare…
        </p>
      )}
      {load.state === 'error' && (
        <div className="vitrine__message" role="alert">
          <p>La vitrine ne répond pas pour l'instant.</p>
          <button type="button" className="button" onClick={retry}>
            Réessayer
          </button>
        </div>
      )}
      {load.state === 'ready' && (
        <div className="grid">
          {shown.map((p) => (
            <PortionCard
              key={p.id}
              portion={p}
              showCategory={searching || tab === ALL}
              inTray={tray[p.id] ?? 0}
              onAdd={add}
            />
          ))}
          {shown.length === 0 && (
            <p className="grid__empty">
              Aucune portion pour « {query} ». Essaie un autre mot, ou <b>Tout</b>.
            </p>
          )}
        </div>
      )}
      <p className="visually-hidden" role="status" aria-live="polite">
        {announce}
      </p>
    </section>
  );
}
