import { useRef, useState, type FormEvent } from 'react';
import { ArrowUpRight, Bot, CalendarDays, MapPin, Send, Sparkles, X } from 'lucide-react';
import { aiApi, eventsApi, type EventItem } from '../api/eventSphereApi';

type ChatMsg = { role: 'user' | 'assistant'; text: string; events?: EventItem[] };



export default function FloatingAiWidget({
  user,
  onOpenEvent,
}: {
  user?: { role?: string; adminScope?: string; adminApplicationStatus?: string } | null;
  onOpenEvent?: (eventId: number) => void;
}) {
  const isGuest = !user;
  const isAdmin = Boolean(user?.role?.toUpperCase().includes('ADMIN'));
  const isApprovedAdmin = isAdmin && Boolean(user?.adminScope && user.adminScope !== 'NONE');
  const isPendingAdmin = isAdmin && !isApprovedAdmin;

  const [open, setOpen] = useState(false);
  const [question, setQuestion] = useState('');
  const [asking, setAsking] = useState(false);
  const [speakingIdx, setSpeakingIdx] = useState<number | null>(null);
  void speakingIdx;
  void setSpeakingIdx;
  const audioRef = useRef<HTMLAudioElement | null>(null);
  const [messages, setMessages] = useState<ChatMsg[]>(() => [
    {
      role: 'assistant',
      text: isGuest
        ? 'Hi! Welcome to EventSphere. Ask me about upcoming public campus events, or sign in to unlock personalized AI help.'
        : isPendingAdmin
          ? 'Hi! Your Admin account is awaiting approval. I can answer profile or approval-status questions.'
          : isApprovedAdmin
            ? 'Hi Admin! Ask me about events, registrations, approvals, refunds, or any platform workflow.'
            : 'Hi! Ask me about upcoming campus events, registration dates, passes, or who your campus admins are.',
    },
  ]);

  const stopAudio = () => {
    if (audioRef.current) {
      audioRef.current.pause();
      audioRef.current = null;
    }
    if ('speechSynthesis' in window) window.speechSynthesis.cancel();
    setSpeakingIdx(null);
  };
  void stopAudio;



  const handleSend = async (e: FormEvent) => {
    e.preventDefault();
    const text = question.trim();
    if (!text || asking) return;
    setQuestion('');
    setMessages((prev) => [...prev, { role: 'user', text }]);
    setAsking(true);
    try {
      if (isGuest) {
        const { data } = await eventsApi.getPage(0, 5);
        const list = Array.isArray(data?.content) ? data.content : [];
        const replyText = list.length > 0
          ? `Here are ${list.length} upcoming public campus events. Sign in or create a Student/Admin account to register, chat, and get full Gemini AI assistance.`
          : 'Sign in or create an EventSphere account (selecting your Karnataka college or adding a new one) to explore and register for campus events.';
        setMessages((prev) => [...prev, { role: 'assistant', text: replyText, events: list.slice(0, 3) }]);
      } else {
        const { data } = await aiApi.ask(text);
        const replyText = data.answer ?? data.reply ?? 'No response was returned.';
        const recs = data.recommendedEvents ?? data.events ?? [];
        setMessages((prev) => [...prev, { role: 'assistant', text: replyText, events: recs }]);
      }
    } catch (err: any) {
      setMessages((prev) => [
        ...prev,
        { role: 'assistant', text: err.response?.data?.message || 'AI Assistant is temporarily unavailable.' },
      ]);
    } finally {
      setAsking(false);
    }
  };

  return (
    <div className="floating-ai-root" aria-live="polite">
      {open && (
        <section className="floating-ai-panel" aria-label="EventSphere AI Assistant">
          <header className="floating-ai-head">
            <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
              <span className="floating-ai-badge"><Sparkles size={15} /></span>
              <div>
                <strong>EventSphere AI</strong>
                <small>
                  {isGuest
                    ? 'Campus Preview'
                    : isPendingAdmin
                      ? 'Approval Pending Mode'
                      : isApprovedAdmin
                        ? 'Admin + Student Guide'
                        : 'Student Guide'}
                </small>
              </div>
            </div>
            <button type="button" className="es-modal-close" onClick={() => setOpen(false)} aria-label="Close AI Assistant">
              <X size={15} />
            </button>
          </header>

          <div className="floating-ai-messages">
            {messages.map((m, idx) => (
              <div
                key={idx}
                className={`floating-ai-bubble ${m.role === 'user' ? 'is-user' : 'is-assistant'}`}
              >
                <div style={{ whiteSpace: 'pre-wrap' }}>{m.text}</div>

                {m.events && m.events.length > 0 && !isPendingAdmin && (
                  <div style={{ display: 'grid', gap: '5px', marginTop: '8px' }}>
                    {m.events.map((ev) => (
                      <button
                        key={ev.eventId}
                        type="button"
                        className="floating-ai-event"
                        onClick={() => {
                          setOpen(false);
                          onOpenEvent?.(ev.eventId);
                        }}
                      >
                        <div>
                          <b>{ev.eventName}</b>
                          <small><CalendarDays size={10} /> {ev.eventDate || 'TBA'} · <MapPin size={10} /> {ev.venue || 'Campus'}</small>
                        </div>
                        <ArrowUpRight size={13} color="#0D99FF" />
                      </button>
                    ))}
                  </div>
                )}
              </div>
            ))}
          </div>

          <form onSubmit={handleSend} className="floating-ai-form">
            <input
              className="es-input"
              value={question}
              onChange={(e) => setQuestion(e.target.value)}
              placeholder={isPendingAdmin ? 'Ask about profile or approval...' : 'Ask EventSphere AI...'}
            />
            <button type="submit" className="es-btn es-btn-primary es-btn-sm" disabled={asking}>
              <Send size={13} />
            </button>
          </form>
        </section>
      )}

      <button
        type="button"
        className="floating-ai-fab"
        onClick={() => setOpen((v) => !v)}
        aria-label={open ? 'Minimize AI Assistant' : 'Open AI Assistant'}
      >
        {open ? <X size={20} /> : <Bot size={21} />}
        <span>{open ? 'Close AI' : 'AI Guide'}</span>
      </button>
    </div>
  );
}
