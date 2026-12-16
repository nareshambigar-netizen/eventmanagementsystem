import { useRef, useState, type FormEvent } from 'react';
import { ArrowUpRight, CalendarDays, MapPin, Mic, MicOff, Send, Sparkles, Video } from 'lucide-react';
import { aiApi, type EventItem } from '../api/eventSphereApi';



export default function AIAssistantPage({
  user,
  onOpenEvent,
}: {
  user?: { role?: string; adminScope?: string };
  onOpenEvent?: (eventId: number) => void;
}) {
  const isAdmin = user?.role?.toUpperCase().includes('ADMIN');
  const isApprovedAdmin = isAdmin && Boolean(user?.adminScope && user.adminScope !== 'NONE');
  const isPendingAdmin = isAdmin && !isApprovedAdmin;

  const quickPrompts = isPendingAdmin
    ? ['Why is my admin account pending?', 'What can I access right now?']
    : isApprovedAdmin
      ? [
          'How do I approve pending admin requests?',
          'How does QR ticket check-in and refund processing work?',
          'List upcoming events and registration status',
        ]
      : [
          'What upcoming campus events are free?',
          'Who are the admins for my college that I can contact?',
          'How do I register and get my QR pass?',
        ];

  const [question, setQuestion] = useState('');
  const [messages, setMessages] = useState<Array<{ role: 'user' | 'assistant'; text: string; events?: EventItem[] }>>([
    {
      role: 'assistant',
      text: isPendingAdmin
        ? 'Hi! Your Admin account is waiting for administrator approval. Ask me about your profile or approval status.'
        : isApprovedAdmin
          ? 'Hi Admin! Ask me about either Student workflows or Admin Console operations, or search educational event-management videos.'
          : 'Hi! Ask me about upcoming campus events, registration dates, passes, who your campus admins are, or search educational event videos.',
    },
  ]);
  const [asking, setAsking] = useState(false);
  const [speakingIdx, setSpeakingIdx] = useState<number | null>(null);
  void speakingIdx;
  void setSpeakingIdx;
  const [listening, setListening] = useState(false);
  const [ytQuery, setYtQuery] = useState('');
  const [videos, setVideos] = useState<any[]>([]);
  const [ytLoading, setYtLoading] = useState(false);
  const [error, setError] = useState('');
  const audioRef = useRef<HTMLAudioElement | null>(null);

  const stopAudio = () => {
    if (audioRef.current) {
      audioRef.current.pause();
      audioRef.current = null;
    }
    if ('speechSynthesis' in window) {
      window.speechSynthesis.cancel();
    }
    setSpeakingIdx(null);
  };
  void stopAudio;



  const startVoiceInput = () => {
    const SpeechRec = (window as any).SpeechRecognition || (window as any).webkitSpeechRecognition;
    if (!SpeechRec) {
      setError('Voice input is not supported in this browser.');
      return;
    }
    setError('');
    const rec = new SpeechRec();
    rec.lang = 'en-IN';
    rec.interimResults = false;
    rec.maxAlternatives = 1;
    setListening(true);
    rec.onresult = (event: any) => {
      const transcript = event.results?.[0]?.[0]?.transcript || '';
      if (transcript) setQuestion((prev) => (prev ? `${prev} ${transcript}` : transcript));
    };
    rec.onerror = () => setListening(false);
    rec.onend = () => setListening(false);
    rec.start();
  };

  const askQuestion = async (promptText: string) => {
    const text = promptText.trim();
    if (!text || asking) return;
    setQuestion('');
    setError('');
    setMessages((prev) => [...prev, { role: 'user', text }]);
    setAsking(true);
    try {
      const { data } = await aiApi.ask(text);
      const replyText = data.answer ?? data.reply ?? 'I could not form a response right now.';
      const recommended = data.recommendedEvents ?? data.events ?? [];
      setMessages((prev) => [...prev, { role: 'assistant', text: replyText, events: recommended }]);
    } catch (err: any) {
      setMessages((prev) => [
        ...prev,
        { role: 'assistant', text: err.response?.data?.message || 'AI Assistant is temporarily unavailable.' },
      ]);
    } finally {
      setAsking(false);
    }
  };

  const handleAsk = async (e: FormEvent) => {
    e.preventDefault();
    await askQuestion(question);
  };

  const searchVideos = async (e: FormEvent) => {
    e.preventDefault();
    if (ytQuery.trim().length < 3) {
      setError('Enter at least 3 characters to search educational & event-management videos.');
      return;
    }
    setError('');
    setYtLoading(true);
    try {
      const { data } = await aiApi.searchYouTube(ytQuery.trim());
      setVideos(Array.isArray(data) ? data : []);
    } catch (err: any) {
      setError(err.response?.data?.message || 'YouTube search is unavailable.');
    } finally {
      setYtLoading(false);
    }
  };

  return (
    <main className="app-page">
      <header className="dashboard-welcome">
        <div>
          <span className="app-eyebrow">SMART CAMPUS GUIDE</span>
          <h1>AI Assistant & Educational Videos</h1>
          <p>
            {isPendingAdmin
              ? 'Limited to profile and approval-status questions until your admin permission is granted.'
              : isApprovedAdmin
                ? 'Full Student & Admin guidance, text responses with optional audio for long answers, and educational event videos.'
                : 'Student campus guide, admin contact lookup, text answers with audio for long replies, and educational event videos.'}
          </p>
        </div>
        <div className="welcome-ticket">
          <Sparkles size={20} />
          <span>
            Gemini AI<br />
            <b>{isPendingAdmin ? 'Pending Mode' : isApprovedAdmin ? 'Admin + Student' : 'Student Guide'}</b>
          </span>
        </div>
      </header>

      {error && <div className="es-notice es-notice-warn">{error}</div>}

      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(320px, 1fr))', gap: '20px', marginTop: '20px' }}>
        <section className="es-card" style={{ display: 'flex', flexDirection: 'column', minHeight: '440px' }}>
          <h2 style={{ margin: '0 0 10px', fontSize: '18px' }}>EventSphere AI Guide</h2>
          <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap', marginBottom: '12px' }}>
            {quickPrompts.map((prompt) => (
              <button
                key={prompt}
                type="button"
                className="es-btn es-btn-outline es-btn-sm"
                disabled={asking}
                onClick={() => void askQuestion(prompt)}
              >
                {prompt}
              </button>
            ))}
          </div>

          <div style={{ flex: 1, display: 'flex', flexDirection: 'column', gap: '10px', overflowY: 'auto', maxHeight: '360px', marginBottom: '12px' }}>
            {messages.map((m, idx) => (
              <div
                key={idx}
                style={{
                  alignSelf: m.role === 'user' ? 'flex-end' : 'flex-start',
                  background: m.role === 'user' ? '#0D99FF' : '#F3FAFF',
                  color: m.role === 'user' ? '#FFFFFF' : '#0F172A',
                  border: m.role === 'user' ? 'none' : '1px solid #BFE5FF',
                  padding: '10px 14px',
                  borderRadius: '12px',
                  maxWidth: '90%',
                  fontSize: '13px',
                  lineHeight: 1.5,
                }}
              >
                <div style={{ whiteSpace: 'pre-wrap' }}>{m.text}</div>

                {m.events && m.events.length > 0 && !isPendingAdmin && (
                  <div style={{ display: 'grid', gap: '6px', marginTop: '10px' }}>
                    {m.events.map((ev) => (
                      <button
                        key={ev.eventId}
                        type="button"
                        onClick={() => onOpenEvent?.(ev.eventId)}
                        style={{
                          textAlign: 'left',
                          background: '#FFFFFF',
                          border: '1px solid #BFE5FF',
                          borderRadius: '10px',
                          padding: '8px 10px',
                          display: 'flex',
                          justifyContent: 'space-between',
                          alignItems: 'center',
                          gap: '8px',
                        }}
                      >
                        <div>
                          <strong style={{ fontSize: '12px', color: '#0877CC', display: 'block' }}>{ev.eventName}</strong>
                          <small style={{ fontSize: '10px', color: '#475569', display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
                            <span><CalendarDays size={10} /> {ev.eventDate || 'TBA'}</span>
                            <span><MapPin size={10} /> {ev.venue || 'Campus'}</span>
                            <span>{ev.registrationFee && ev.registrationFee > 0 ? `₹${ev.registrationFee}` : 'Free'}</span>
                          </small>
                        </div>
                        <ArrowUpRight size={14} color="#0D99FF" />
                      </button>
                    ))}
                  </div>
                )}
              </div>
            ))}
          </div>

          <form onSubmit={handleAsk} style={{ display: 'flex', gap: '8px' }}>
            <button
              type="button"
              className={`es-btn ${listening ? 'es-btn-yellow' : 'es-btn-outline'}`}
              onClick={startVoiceInput}
              title="Voice input"
              aria-label="Voice input"
            >
              {listening ? <MicOff size={15} /> : <Mic size={15} />}
            </button>
            <input
              className="es-input"
              value={question}
              onChange={(e) => setQuestion(e.target.value)}
              placeholder="Ask in text (audio available for longer answers)..."
            />
            <button type="submit" className="es-btn es-btn-primary" disabled={asking}>
              <Send size={14} /> {asking ? '...' : 'Ask'}
            </button>
          </form>
        </section>

        <section className="es-card">
          <h2 style={{ margin: '0 0 12px', fontSize: '18px', display: 'flex', alignItems: 'center', gap: '8px' }}>
            <Video size={18} color="#0D99FF" /> Educational & Event Management Videos
          </h2>
          <form onSubmit={searchVideos} style={{ display: 'flex', gap: '8px', marginBottom: '14px' }}>
            <input
              className="es-input"
              value={ytQuery}
              onChange={(e) => setYtQuery(e.target.value)}
              placeholder="Search event planning, hackathon prep, workshops..."
            />
            <button type="submit" className="es-btn es-btn-yellow" disabled={ytLoading}>
              {ytLoading ? '...' : 'Search'}
            </button>
          </form>
          {videos.length === 0 ? (
            <div className="empty-state">
              <p>Results are scoped to educational and campus event-management videos.</p>
            </div>
          ) : (
            <div style={{ display: 'grid', gap: '10px' }}>
              {videos.map((v, i) => (
                <a
                  key={v.videoId || i}
                  href={v.watchUrl || `https://www.youtube.com/watch?v=${v.videoId}`}
                  target="_blank"
                  rel="noreferrer"
                  className="registration-card"
                  style={{ textDecoration: 'none' }}
                >
                  {v.thumbnailUrl && (
                    <img src={v.thumbnailUrl} alt="" style={{ width: '76px', height: '48px', objectFit: 'cover', borderRadius: '8px' }} />
                  )}
                  <div>
                    <h3>{v.title}</h3>
                    <p>{v.channelTitle}</p>
                  </div>
                </a>
              ))}
            </div>
          )}
        </section>
      </div>
    </main>
  );
}
