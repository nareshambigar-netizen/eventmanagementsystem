import { ArrowRight, CalendarDays, ShieldCheck, Ticket } from 'lucide-react';

export default function Home({ onExplore }: { onExplore: () => void }) {
  return <main className="home-page">
    <section className="home-hero"><div className="home-hero-glow"/><span className="home-kicker"><i/> YOUR CAMPUS, IN MOTION</span><h1>Find your next<br/><em>great moment.</em></h1><p>Discover campus events, meet your people, and make the most of every semester.</p><button className="home-cta" onClick={onExplore}>Explore events <ArrowRight size={18}/></button><div className="home-hero-ticket"><CalendarDays/><span>One campus.<br/><b>Endless possibilities.</b></span></div><div className="home-orbit home-orbit-one"/><div className="home-orbit home-orbit-two"/></section>
    <section className="home-features"><div className="home-section-intro"><span className="app-eyebrow">MADE FOR CAMPUS LIFE</span><h2>Everything starts<br/>with showing up.</h2><p>From finding a workshop to keeping your ticket close, EventSphere makes it easy to take part.</p></div><div className="home-feature-grid"><Feature icon={<CalendarDays/>} title="Events across campus" text="Find fests, workshops and competitions from your college community."/><Feature icon={<ShieldCheck/>} title="Secure registration" text="Register confidently with payment confirmations verified by the server."/><Feature icon={<Ticket/>} title="Your events, together" text="Keep your registrations and event details close at hand."/></div></section>
  </main>;
}
function Feature({ icon, title, text }: { icon: React.ReactNode; title: string; text: string }) { return <article className="home-feature"><span>{icon}</span><h3>{title}</h3><p>{text}</p></article>; }
