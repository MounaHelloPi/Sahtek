import { useCallback, useEffect, useMemo, useRef, useState, type PointerEvent } from 'react';
import { ALL, BEST_SELLERS, tabs, visiblePortions, type Portion } from '../catalog';
import type { CatalogLoad } from '../hooks/useCatalog';
import { useSlowLoading } from '../hooks/useSlowLoading';
import { PortionCard } from './PortionCard';

interface Props {
  load: CatalogLoad;
  onRetry: () => void;
  /** Nombre de chaque portion dans le plateau, toutes boîtes confondues (pastille « ×n »). */
  counts: Record<string, number>;
  onAdd: (portion: Portion, card: HTMLElement) => void;
  onDragStart: (event: PointerEvent<HTMLElement>, portion: Portion) => void;
  /** Portion en main pendant un glisser, et portion lâchée hors d'une boîte (la carte tremble). */
  draggingId: string | null;
  missedId: string | null;
  /** Boîte où va « + Ajouter », nommée sur les cartes quand le plateau a au moins deux boîtes (mobile). */
  destination?: string;
  /** Mobile (< 600 px) : la recherche se replie derrière un bouton « Chercher ». */
  compact?: boolean;
}

/**
 * Vitrine (FR-2) : onglets par catégorie, recherche, cartes. « + Ajouter » remplit la boîte active ;
 * à la souris ou au stylet, on peut aussi glisser une carte sur la boîte de son choix (FR-46c).
 */
export function Vitrine({ load, onRetry, counts, onAdd, onDragStart, draggingId, missedId, destination, compact = false }: Props) {
  const waking = useSlowLoading(load.state === 'loading');
  const [tab, setTab] = useState(BEST_SELLERS);
  const [query, setQuery] = useState('');
  const [searchOpen, setSearchOpen] = useState(false);

  const portions = load.state === 'ready' ? load.portions : [];
  const tabList = useMemo(() => tabs(portions), [portions]);
  // Accueil : « Les plus vendus » s'il existe, sinon « Tout ». Un onglet absent ne reste jamais actif.
  const activeTab = tabList.some((t) => t.key === tab) ? tab : ALL;
  const shown = useMemo(() => visiblePortions(portions, activeTab, query), [portions, activeTab, query]);
  const searching = query.trim() !== '';

  // Téléphone : les catégories se suivent sur une seule page ; la barre fixe suit la catégorie en cours.
  const continuous = compact && !searching;
  const sections = useMemo(
    () => (continuous ? tabList.filter((t) => t.key !== ALL).map((t) => ({ tab: t, items: visiblePortions(portions, t.key, '') })) : []),
    [continuous, tabList, portions],
  );
  const rootRef = useRef<HTMLElement>(null);
  const tabsRef = useRef<HTMLDivElement>(null);
  const [current, setCurrent] = useState('');
  const barHeight = () => rootRef.current?.querySelector<HTMLElement>('.vitrine__bar')?.offsetHeight ?? 0;
  const spy = useCallback(() => {
    const root = rootRef.current;
    const sc = root?.closest<HTMLElement>('.zone-panel__scroll');
    if (!root || !sc) return;
    const line = sc.getBoundingClientRect().top + barHeight() + 24;
    let key = '';
    root.querySelectorAll<HTMLElement>('[data-cat]').forEach((el, i) => {
      if (i === 0 || el.getBoundingClientRect().top <= line) key = el.dataset.cat ?? key;
    });
    if (sc.scrollTop + sc.clientHeight >= sc.scrollHeight - 4) {
      const all = root.querySelectorAll<HTMLElement>('[data-cat]');
      key = all[all.length - 1]?.dataset.cat ?? key;
    }
    setCurrent(key);
  }, []);
  useEffect(() => {
    if (!continuous) return;
    const sc = rootRef.current?.closest<HTMLElement>('.zone-panel__scroll');
    if (!sc) return;
    let raf = 0;
    const onScroll = () => {
      cancelAnimationFrame(raf);
      raf = requestAnimationFrame(spy);
    };
    sc.addEventListener('scroll', onScroll, { passive: true });
    spy();
    return () => {
      cancelAnimationFrame(raf);
      sc.removeEventListener('scroll', onScroll);
    };
  }, [continuous, spy, sections]);
  // La barre des catégories glisse à gauche pour garder l'onglet courant visible.
  useEffect(() => {
    const bar = tabsRef.current;
    const btn = bar?.querySelector<HTMLElement>('button[aria-pressed="true"]');
    if (!continuous || !bar || !btn || typeof bar.scrollTo !== 'function') return;
    bar.scrollTo({ left: current === sections[0]?.tab.key ? 0 : Math.max(0, btn.offsetLeft - 12), behavior: 'smooth' });
  }, [current, continuous, sections]);

  // Indice « Fais défiler » (maquette) : la grille déborde et son bas n'est pas atteint.
  const gridRef = useRef<HTMLDivElement>(null);
  const [more, setMore] = useState(false);
  useEffect(() => {
    const grid = gridRef.current;
    if (!grid) return;
    const measure = () => setMore(grid.scrollHeight - grid.scrollTop - grid.clientHeight > 8);
    measure();
    grid.addEventListener('scroll', measure, { passive: true });
    const observer = typeof ResizeObserver === 'undefined' ? undefined : new ResizeObserver(measure);
    observer?.observe(grid);
    return () => {
      grid.removeEventListener('scroll', measure);
      observer?.disconnect();
    };
  }, [shown, load.state]);

  return (
    <section className="vitrine" aria-labelledby="vitrine-title" ref={rootRef}>
      <h2 id="vitrine-title" className="visually-hidden">
        La vitrine
      </h2>
      {load.state === 'ready' && (
        <div className="vitrine__bar">
          <div className="tabs" role="group" aria-label="Catégories" ref={tabsRef}>
            {compact && (
              <button
                type="button"
                className="tab tab--search"
                aria-expanded={searchOpen}
                aria-controls="vitrine-search"
                onClick={() => {
                  if (searchOpen) setQuery('');
                  setSearchOpen((open) => !open);
                }}
              >
                🔍 Chercher
              </button>
            )}
            {tabList.filter((t) => !continuous || t.key !== ALL).map((t) => {
              const on = continuous ? t.key === current : !searching && t.key === activeTab;
              return (
                <button
                  key={t.key}
                  type="button"
                  className="tab"
                  aria-pressed={on}
                  onClick={() => {
                    if (continuous) {
                      const el = rootRef.current?.querySelector<HTMLElement>(`[data-cat="${t.key}"]`);
                      if (el) {
                        setCurrent(t.key);
                        if (typeof el.scrollIntoView === 'function') el.scrollIntoView({ behavior: 'smooth', block: 'start' });
                        return;
                      }
                    }
                    setTab(t.key);
                    setQuery('');
                  }}
                >
                  {t.label} <span className="tab__count">{t.count}</span>
                </button>
              );
            })}
          </div>
          <span
            className="indicative"
            title="Quantités, protéines et IG indicatifs"
            aria-label="Quantités, protéines et IG indicatifs"
          >
            <span aria-hidden="true">ⓘ</span> indicatif
          </span>
          <div id="vitrine-search" className={compact && !searchOpen ? 'search search--folded' : 'search'}>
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
              tabIndex={compact && !searchOpen ? -1 : undefined}
            />
          </div>
        </div>
      )}

      {load.state === 'loading' && (
        <p className="vitrine__message" role="status">
          La vitrine se prépare…
          {waking && (
            <>
              <br />
              Le serveur se réveille, ça peut prendre une minute.
            </>
          )}
        </p>
      )}
      {load.state === 'error' && (
        <div className="vitrine__message" role="alert">
          <p>La vitrine ne répond pas pour l'instant.</p>
          <button type="button" className="button" onClick={onRetry}>
            Réessayer
          </button>
        </div>
      )}
      {load.state === 'ready' && continuous && (
        <div className="vitrine__flow">
          {sections.map(({ tab: t, items }) => (
            <section key={t.key} className="vitrine__cat" data-cat={t.key} aria-label={t.label} style={{ scrollMarginTop: barHeight() + 4 }}>
              <h3 className="vitrine__cat-title">{t.label}</h3>
              <div className="grid">
                {items.map((p) => (
                  <PortionCard
                    key={p.id}
                    portion={p}
                    showCategory={false}
                    inTray={counts[p.id] ?? 0}
                    dragging={draggingId === p.id}
                    shaking={missedId === p.id}
                    destination={destination}
                    onAdd={onAdd}
                    onDragStart={onDragStart}
                  />
                ))}
              </div>
            </section>
          ))}
        </div>
      )}
      {load.state === 'ready' && !continuous && (
        <div className="grid" ref={gridRef}>
          {shown.map((p) => (
            <PortionCard
              key={p.id}
              portion={p}
              showCategory={searching || activeTab === ALL || activeTab === BEST_SELLERS}
              inTray={counts[p.id] ?? 0}
              dragging={draggingId === p.id}
              shaking={missedId === p.id}
              destination={destination}
              onAdd={onAdd}
              onDragStart={onDragStart}
            />
          ))}
          {shown.length === 0 && (
            <p className="grid__empty">
              Aucune portion pour « {query} ». Essaie un autre mot, ou <b>Tout</b>.
            </p>
          )}
        </div>
      )}
      {load.state === 'ready' && !continuous && more && (
        <div className="vitrine__more" aria-hidden="true">
          <span>↓ Fais défiler · {shown.length} portions</span>
        </div>
      )}
    </section>
  );
}
