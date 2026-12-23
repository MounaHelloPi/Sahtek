import { useEffect, useRef, useState, type FormEvent, type KeyboardEvent } from 'react';
import { createPortal } from 'react-dom';
import {
  SamiBusyError,
  SamiHttpError,
  describeActions,
  parseWithSami,
  rewriteWith,
  sendAnswer,
  type SamiAction,
  type SamiQuestion,
  type SamiReply,
} from '../sami';
import type { Tray } from '../tray';

/**
 * Discussion avec Sami (FR-35, FR-37, FR-40) : panneau à gauche de la vitrine. Sami propose, le client
 * confirme ; rien n'est ajouté au plateau avant « Ajouter à mes boîtes ». Pas de stock dans le texte.
 */

const WELCOME =
  "Ahla bik ! Moi c'est Sami, assistant de commande. Dis-moi ce que tu veux comme au comptoir, par exemple « 2 boîtes avec escalope et méchouia ». Je ne touche à rien sans ton OK.";
const MAX_LENGTH = 300; // même plafond que le serveur (SamiController)
const TOO_LONG = `Samahni, ton message est trop long. Garde ${MAX_LENGTH} caractères au plus, ou découpe ta commande.`;
const NOTICE =
  "Simulation : aucune commande réelle, aucune livraison. Quand tu confirmes un mot, Sami retient ce mot seul (jamais ta phrase) pendant 30 jours au plus.";
const DOWN = 'Samahni ! Sami revient vite. La vitrine marche sans lui.';

function questionText(q: SamiQuestion): string {
  const names = q.options.map((o) => o.name);
  return q.options.length === 1
    ? `« ${q.word} » : tu veux dire ${names[0]} ?`
    : `« ${q.word} » : tu veux dire laquelle ? ${names.join(', ')}.`;
}

interface Message {
  who: 'sami' | 'client';
  text: string;
  lines?: string[];
}

interface Props {
  tray: Tray;
  nameOf: (portionId: string) => string;
  /** Toutes les portions du catalogue : pour répondre « non, une autre portion ». */
  portions?: { id: string; name: string }[];
  onApply: (actions: SamiAction[]) => void;
  onClose: () => void;
  /** Panneau latéral du web : sorti de la bande de zones (qui glisse avec un transform) pour rester collé à l'écran. */
  /** Dit à la vitrine si Sami répond (faux : sa vignette est grisée, FR-46f). */
  onAvailability?: (available: boolean) => void;
  portal?: boolean;
}

export function SamiChat({ tray, nameOf, portions = [], onApply, onClose, onAvailability, portal = false }: Props) {
  const [messages, setMessages] = useState<Message[]>([{ who: 'sami', text: WELCOME }]);
  const [draft, setDraft] = useState('');
  const [pending, setPending] = useState<SamiReply | null>(null);
  const [busy, setBusy] = useState(false);
  const [down, setDown] = useState(false);
  const [question, setQuestion] = useState<SamiQuestion | null>(null);
  const [lastText, setLastText] = useState('');
  const [choosing, setChoosing] = useState(false);
  const [otherId, setOtherId] = useState('');
  const logRef = useRef<HTMLDivElement>(null);

  // Le fil descend toujours jusqu'au dernier message et à ses boutons.
  useEffect(() => {
    const log = logRef.current;
    if (log) log.scrollTop = log.scrollHeight;
  }, [messages, busy, pending]);

  /** `silent` : relecture d'une phrase déjà affichée, après une réponse du client à une question. */
  async function send(raw: string, silent = false) {
    const text = raw.trim();
    if (!text || busy || down) return;
    if (!silent) setMessages((m) => [...m, { who: 'client', text }]);
    setDraft('');
    setPending(null);
    setQuestion(null);
    setChoosing(false);
    setLastText(text);
    setBusy(true);
    try {
      const reply = await parseWithSami(text, tray);
      onAvailability?.(true);
      const notes = reply.messages.map((t): Message => ({ who: 'sami', text: t }));
      if (reply.questions.length > 0) {
        const q = reply.questions[0];
        setQuestion(q);
        setOtherId('');
        setMessages((m) => [...m, { who: 'sami', text: questionText(q) }, ...notes]);
      } else if (reply.actions.length > 0) {
        const lines = describeActions(tray, reply.actions, nameOf);
        setPending(reply);
        setMessages((m) => [...m, { who: 'sami', text: 'Je te propose :', lines }, ...notes]);
      } else {
        setMessages((m) => [...m, ...notes]);
      }
    } catch (error) {
      if (error instanceof SamiBusyError) {
        setMessages((m) => [...m, { who: 'sami', text: error.message }]);
        return;
      }
      if (error instanceof SamiHttpError && error.status === 400) {
        setMessages((m) => [...m, { who: 'sami', text: TOO_LONG }]);
      } else {
        setDown(true);
        onAvailability?.(false);
        setMessages((m) => [...m, { who: 'sami', text: DOWN }]);
      }
    } finally {
      setBusy(false);
    }
  }

  function answer(kind: 'YES' | 'NO' | 'OTHER' | 'NONE', chosenId?: string) {
    if (!question) return;
    const q = question;
    if (kind === 'NO') {
      setChoosing(true);
      return;
    }
    const picked = kind === 'YES' ? (chosenId ?? q.options[0]?.portionId) : chosenId;
    void sendAnswer(tray, q, kind === 'YES' && chosenId && chosenId !== q.options[0]?.portionId ? 'OTHER' : kind, picked);
    if (kind === 'NONE' || !picked) {
      setQuestion(null);
      setMessages((m) => [...m, { who: 'sami', text: "D'accord, je ne l'ajoute pas. Reformule ou choisis dans la vitrine." }]);
      return;
    }
    const name = nameOf(picked);
    setMessages((m) => [...m, { who: 'client', text: `C'est ${name}` }, { who: 'sami', text: 'Merci, noté !' }]);
    void send(rewriteWith(lastText, q.word, name), true);
  }

  function confirm() {
    if (!pending) return;
    onApply(pending.actions);
    setPending(null);
    setMessages((m) => [...m, { who: 'sami', text: 'Ajouté à tes boîtes. Tu peux encore changer, par exemple : « enlève le pain de la boîte 2 ».' }]);
  }

  function correct() {
    setPending(null);
    setMessages((m) => [...m, { who: 'sami', text: "D'accord, dis-moi ce qu'il faut changer." }]);
  }

  function onSubmit(event: FormEvent) {
    event.preventDefault();
    void send(draft);
  }

  function onKeyDown(event: KeyboardEvent<HTMLElement>) {
    if (event.key === 'Escape') onClose();
  }

  const chat = (
    <aside className="sami-chat" role="dialog" aria-labelledby="sami-chat-title" onKeyDown={onKeyDown}>
      <header className="sami-chat__head">
        <h2 id="sami-chat-title">Sami</h2>
        <p>Assistant de commande</p>
        <button type="button" className="sami-chat__close" onClick={onClose} aria-label="Fermer la discussion">
          ×
        </button>
      </header>

      <p className="sami-chat__note">{NOTICE}</p>

      <div className="sami-chat__log" aria-live="polite" ref={logRef}>
        {messages.map((m, i) => (
          <div key={i} className={`sami-chat__msg sami-chat__msg--${m.who}`}>
            <p>{m.text}</p>
            {m.lines && (
              <ul>
                {m.lines.flatMap((line) => line.split('\n')).map((line, j) => (
                  <li key={j}>{line}</li>
                ))}
              </ul>
            )}
          </div>
        ))}
        {busy && (
          <div className="sami-chat__msg sami-chat__msg--sami">
            <p>Sami écrit…</p>
          </div>
        )}
      </div>

      {question && (
        <div className="sami-chat__question" role="group" aria-label="Question de Sami">
          {!choosing ? (
            <>
              {question.options.map((o) => (
                <button key={o.portionId} type="button" className="sami-chat__primary" onClick={() => answer('YES', o.portionId)}>
                  {question.options.length === 1 ? `Oui, c'est ${o.name}` : `C'est ${o.name}`}
                  {o.available ? '' : ' (bientôt de retour)'}
                </button>
              ))}
              {portions.length > 0 && (
                <button type="button" className="sami-chat__secondary" onClick={() => answer('NO')}>
                  Non, une autre portion
                </button>
              )}
              <button type="button" className="sami-chat__secondary" onClick={() => answer('NONE')}>
                Aucune de ces portions
              </button>
            </>
          ) : (
            <>
              <label htmlFor="sami-other">Quelle portion voulais-tu ?</label>
              <select id="sami-other" value={otherId} onChange={(e) => setOtherId(e.target.value)}>
                <option value="">Choisis une portion…</option>
                {portions.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.name}
                  </option>
                ))}
              </select>
              <button type="button" className="sami-chat__primary" disabled={!otherId} onClick={() => answer('OTHER', otherId)}>
                Valider
              </button>
            </>
          )}
        </div>
      )}

      {pending && (
        <div className="sami-chat__confirm">
          <button type="button" className="sami-chat__primary" onClick={confirm}>
            Ajouter à mes boîtes
          </button>
          <button type="button" className="sami-chat__secondary" onClick={correct}>
            Corriger
          </button>
        </div>
      )}

      <form className="sami-chat__form" onSubmit={onSubmit}>
        <label htmlFor="sami-draft">Décris ta commande</label>
        <textarea
          id="sami-draft"
          rows={4}
          maxLength={MAX_LENGTH}
          value={draft}
          disabled={down}
          placeholder="Écris à Sami… (ex. 2 boîtes avec escalope et riz)"
          onChange={(e) => setDraft(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === 'Enter' && !e.shiftKey) {
              e.preventDefault();
              void send(draft);
            }
          }}
        />
        <button type="submit" className="sami-chat__primary" disabled={busy || down || !draft.trim()}>
          Envoyer
        </button>
      </form>
    </aside>
  );
  return portal ? createPortal(chat, document.body) : chat;
}
