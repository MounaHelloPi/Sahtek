import { useEffect, useRef, useState, type FormEvent, type KeyboardEvent } from 'react';
import { createPortal } from 'react-dom';
import { describeActions, parseWithSami, SamiHttpError, type SamiAction, type SamiReply } from '../sami';
import type { Tray } from '../tray';

/**
 * Discussion avec Sami (FR-35, FR-37, FR-40) : panneau à gauche de la vitrine. Sami propose, le client
 * confirme ; rien n'est ajouté au plateau avant « Ajouter à mes boîtes ». Pas de stock dans le texte.
 */

const WELCOME =
  "Ahla bik ! Moi c'est Sami, assistant de commande. Dis-moi ce que tu veux comme au comptoir, par exemple « 2 boîtes avec escalope et méchouia ». Je ne touche à rien sans ton OK.";
const MAX_LENGTH = 300; // même plafond que le serveur (SamiController)
const TOO_LONG = `Samahni, ton message est trop long. Garde ${MAX_LENGTH} caractères au plus, ou découpe ta commande.`;
const DOWN = 'Samahni ! Sami revient vite. La vitrine marche sans lui.';

interface Message {
  who: 'sami' | 'client';
  text: string;
  lines?: string[];
}

interface Props {
  tray: Tray;
  nameOf: (portionId: string) => string;
  onApply: (actions: SamiAction[]) => void;
  onClose: () => void;
  /** Panneau latéral du web : sorti de la bande de zones (qui glisse avec un transform) pour rester collé à l'écran. */
  portal?: boolean;
}

export function SamiChat({ tray, nameOf, onApply, onClose, portal = false }: Props) {
  const [messages, setMessages] = useState<Message[]>([{ who: 'sami', text: WELCOME }]);
  const [draft, setDraft] = useState('');
  const [pending, setPending] = useState<SamiReply | null>(null);
  const [busy, setBusy] = useState(false);
  const [down, setDown] = useState(false);
  const logRef = useRef<HTMLDivElement>(null);

  // Le fil descend toujours jusqu'au dernier message et à ses boutons.
  useEffect(() => {
    const log = logRef.current;
    if (log) log.scrollTop = log.scrollHeight;
  }, [messages, busy, pending]);

  async function send(raw: string) {
    const text = raw.trim();
    if (!text || busy || down) return;
    setMessages((m) => [...m, { who: 'client', text }]);
    setDraft('');
    setPending(null);
    setBusy(true);
    try {
      const reply = await parseWithSami(text, tray);
      const notes = reply.messages.map((t): Message => ({ who: 'sami', text: t }));
      if (reply.actions.length > 0) {
        const lines = describeActions(tray, reply.actions, nameOf);
        setPending(reply);
        setMessages((m) => [...m, { who: 'sami', text: 'Je te propose :', lines }, ...notes]);
      } else {
        setMessages((m) => [...m, ...notes]);
      }
    } catch (error) {
      if (error instanceof SamiHttpError && error.status === 400) {
        setMessages((m) => [...m, { who: 'sami', text: TOO_LONG }]);
      } else {
        setDown(true);
        setMessages((m) => [...m, { who: 'sami', text: DOWN }]);
      }
    } finally {
      setBusy(false);
    }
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
