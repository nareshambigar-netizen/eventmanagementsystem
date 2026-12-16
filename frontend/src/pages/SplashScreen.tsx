import { useRef, useState, type PointerEvent } from 'react';
import { ArrowDown, Sparkles } from 'lucide-react';
import './SplashScreen.css';

export default function SplashScreen({ onEnter }: { onEnter: () => void }) {
  const [opening, setOpening] = useState(false);
  const [pull, setPull] = useState(0);
  const startY = useRef<number | null>(null);
  const timer = useRef<number | undefined>(undefined);

  const enter = () => {
    if (opening) return;
    setOpening(true);
    timer.current = window.setTimeout(onEnter, 1000);
  };
  const onPointerDown = (event: PointerEvent<HTMLButtonElement>) => { startY.current = event.clientY; event.currentTarget.setPointerCapture(event.pointerId); };
  const onPointerMove = (event: PointerEvent<HTMLButtonElement>) => {
    if (startY.current === null) return;
    setPull(Math.max(0, Math.min(44, event.clientY - startY.current)));
  };
  const onPointerUp = () => { const pulled = pull > 18; startY.current = null; setPull(0); if (pulled) enter(); };

  return (
    <main className={`splash-screen ${opening ? 'is-opening' : ''}`}>
      <div className="splash-noise" aria-hidden="true" />
      <div className="splash-aurora" aria-hidden="true" />
      <div className="splash-particles" aria-hidden="true">
        <span /><span /><span /><span /><span /><span />
      </div>
      <header className="splash-brand"><span><Sparkles size={17} /> EVENTSPHERE</span><span>AN EXPERIENCE TO BEGIN</span></header>
      <section className="splash-content" aria-label="Welcome to EventSphere">
        <p className="splash-kicker">A LITTLE LIGHT. A WHOLE LOT OF POSSIBILITY.</p>
        <h1>RADHE<span>—</span>RADHE</h1>
        <p className="splash-subtitle">Let the light lead you to your next unforgettable moment.</p>
        <div className="splash-art" aria-hidden="true">
          <div className="splash-halo" />
          <div className="radha-art">
            <svg viewBox="0 0 250 350" role="img" aria-label="Decorative Radha-inspired silhouette">
              <defs><linearGradient id="veil" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#FFF1C2"/><stop offset="1" stopColor="#0D99FF"/></linearGradient><linearGradient id="sari" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#0877CC"/><stop offset="1" stopColor="#075B99"/></linearGradient></defs>
              <circle cx="126" cy="76" r="56" fill="none" stroke="#f7d9aa" strokeOpacity=".5" strokeWidth="1" />
              <path d="M70 105c-23 40-39 89-41 155l-7 48h219l-8-51c-8-65-22-121-53-153-21 27-48 39-110 1Z" fill="url(#sari)" />
              <path d="M69 102c9-42 41-69 79-62 26 4 45 24 53 51-19-18-29-34-34-52-21 23-56 28-92 63Z" fill="url(#veil)" />
              <path d="M91 109c10 12 26 18 41 17 15-1 29-9 39-21-7 36-23 55-41 55-18 0-33-16-39-51Z" fill="#BFE5FF" />
              <path d="M103 120c6 3 11 3 15 0m26 0c5 3 10 3 15 0" fill="none" stroke="#102A3A" strokeWidth="3" strokeLinecap="round" />
              <path d="M130 126v13m-7 9c6 3 12 3 18 0" fill="none" stroke="#075B99" strokeWidth="2" strokeLinecap="round" />
              <path d="M91 168c25 22 53 22 78-2l34 42-23 91H88l-28-84Z" fill="#e8b188" />
              <path d="m77 174 52 40 54-46 36 78-37 68H67l-31-62Z" fill="url(#sari)" />
              <path d="m99 183 31 32 33-37" fill="none" stroke="#f3d194" strokeWidth="4" />
              <circle cx="130" cy="49" r="6" fill="#FFD438"/><path d="M126 36h8m-4-8v16" stroke="#FFD438" strokeWidth="2" />
            </svg>
          </div>
          <div className="splash-floor" />
          <div className="lamp-glow" />
          <div className="lamp-table"><span className="table-edge" /><span className="table-leg" /></div>
          <span className="lamp-cord" />
          <button className="lamp-pull" style={{ transform: `translate(-50%, ${pull}px)` }} onClick={enter} onPointerDown={onPointerDown} onPointerMove={onPointerMove} onPointerUp={onPointerUp} onPointerCancel={onPointerUp} aria-label="Pull the lamp to enter EventSphere" title="Pull to enter">
            <span className="lamp-shade" /><span className="lamp-neck" /><span className="lamp-base" />
          </button>
        </div>
        <button className="splash-enter" onClick={enter}><ArrowDown size={16} /> Pull the lamp to enter</button>
        <p className="splash-note">Tap the lamp or pull it down gently</p>
      </section>
      <footer className="splash-footer"><span>YOUR CAMPUS, IN MOTION</span><span>MADE FOR MOMENTS THAT MATTER</span></footer>
      <div className="splash-flash" />
    </main>
  );
}
