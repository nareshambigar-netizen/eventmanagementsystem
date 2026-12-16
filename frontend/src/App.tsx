import { useEffect, useState } from 'react';
import AuthPage from './pages/AuthPage';
import Navbar from './components/Navbar';
import FloatingAiWidget from './components/FloatingAiWidget';
import Home from './pages/Home';
import SplashScreen from './pages/SplashScreen';
import StudentDashboard from './pages/StudentDashboard';
import AdminDashboard from './pages/AdminDashboard';
import SocialHubPage from './pages/SocialHubPage';
import AIAssistantPage from './pages/AIAssistantPage';
import NotificationsPage from './pages/NotificationsPage';
import ProfilePage from './pages/ProfilePage';
import { notificationsApi } from './api/eventSphereApi';
import './App.css';

type User = {
  userId?: number;
  name: string;
  email: string;
  role: string;
  adminScope?: string;
  adminApplicationStatus?: string;
  token?: string;
  mobile?: string;
  collegeName?: string;
  department?: string;
  year?: number;
  profilePhoto?: string;
};
type Stage = 'splash' | 'auth' | 'dashboard';
type Page = 'home' | 'discover' | 'dashboard' | 'social' | 'ai' | 'notifications' | 'profile';

function getInitialDeepLinkedEventId(): number | null {
  try {
    const raw = new URLSearchParams(window.location.search).get('event');
    if (!raw) return null;
    const parsed = Number(raw);
    return Number.isInteger(parsed) && parsed > 0 ? parsed : null;
  } catch {
    return null;
  }
}

export default function App() {
  const [user, setUser] = useState<User | null>(() => {
    try {
      const saved = localStorage.getItem('user');
      return saved ? (JSON.parse(saved) as User) : null;
    } catch {
      localStorage.removeItem('user');
      return null;
    }
  });
  const [deepLinkEventId, setDeepLinkEventId] = useState<number | null>(() => getInitialDeepLinkedEventId());
  const [stage, setStage] = useState<Stage>(() => (user ? 'dashboard' : deepLinkEventId ? 'auth' : 'splash'));
  const [page, setPage] = useState<Page>(() => (deepLinkEventId ? 'discover' : 'dashboard'));
  const [unreadCount, setUnreadCount] = useState(0);
  const [transition, setTransition] = useState('');
  const [dashboardKey, setDashboardKey] = useState(0);

  const isAdmin = Boolean(user?.role?.toUpperCase().includes('ADMIN'));
  const isApprovedAdmin = isAdmin && Boolean(user?.adminScope && user.adminScope !== 'NONE');
  const isPendingAdmin = isAdmin && !isApprovedAdmin;

  useEffect(() => {
    const handleAuthExpired = () => {
      setUser(null);
      setUnreadCount(0);
      setStage('auth');
    };
    window.addEventListener('eventsphere:auth-expired', handleAuthExpired);
    return () => window.removeEventListener('eventsphere:auth-expired', handleAuthExpired);
  }, []);

  useEffect(() => {
    if (!transition) return;
    const timer = window.setTimeout(() => {
      setStage('dashboard');
      setTransition('');
      setDashboardKey((key) => key + 1);
    }, 420);
    return () => window.clearTimeout(timer);
  }, [transition]);

  useEffect(() => {
    if (!user || isPendingAdmin) return;
    notificationsApi.getUnreadCount().then(({ data }) => setUnreadCount(Number(data) || 0)).catch(() => {});
  }, [user, page, isPendingAdmin]);

  const handleLogin = (loggedInUser: User, token: string) => {
    localStorage.setItem('token', token);
    localStorage.setItem('user', JSON.stringify(loggedInUser));
    setUser(loggedInUser);
    const adminUser = loggedInUser.role?.toUpperCase().includes('ADMIN');
    const approvedAdminUser = adminUser && Boolean(loggedInUser.adminScope && loggedInUser.adminScope !== 'NONE');
    setPage(deepLinkEventId && (!adminUser || approvedAdminUser) ? 'discover' : 'dashboard');
    setTransition(adminUser ? 'app-exit-left' : 'app-exit-right');
  };

  const logout = () => {
    localStorage.removeItem('token');
    localStorage.removeItem('user');
    setUser(null);
    setUnreadCount(0);
    setStage('auth');
    setPage('home');
  };

  const openEventInDiscovery = (eventId: number) => {
    if (!user) {
      setDeepLinkEventId(eventId);
      setStage('auth');
      return;
    }
    if (isPendingAdmin) return;
    setDeepLinkEventId(eventId);
    setPage('discover');
    try {
      const url = new URL(window.location.href);
      url.searchParams.set('event', String(eventId));
      window.history.replaceState({}, '', url.toString());
    } catch {
      // Ignore URL update errors
    }
  };

  const clearDeepLinkEvent = () => {
    setDeepLinkEventId(null);
    try {
      const url = new URL(window.location.href);
      url.searchParams.delete('event');
      window.history.replaceState({}, '', url.toString());
    } catch {
      // Ignore URL update errors
    }
  };

  const renderMainContent = () => {
    if (stage === 'splash') return <SplashScreen onEnter={() => setStage('auth')} />;
    if (stage === 'auth' || transition) {
      return <div className={transition || 'app-auth-enter'}><AuthPage onLoginSuccess={handleLogin} /></div>;
    }
    if (!user) return <SplashScreen onEnter={() => setStage('auth')} />;

    const activeSafePage: Page = isPendingAdmin && !['dashboard', 'ai', 'profile'].includes(page) ? 'dashboard' : page;

    return (
      <div className="app-dashboard-enter">
        <Navbar user={user} activePage={activeSafePage} unreadCount={unreadCount} onNavigate={(target) => setPage(target as Page)} />
        {!isPendingAdmin && activeSafePage === 'home' && <Home onExplore={() => setPage('discover')} />}
        {!isPendingAdmin && activeSafePage === 'discover' && (
          <main className="app-page">
            <header className="app-page-heading">
              <span>EVENTSPHERE / EXPLORE</span>
              <h1>Discover events</h1>
              <p>Find your next campus experience.</p>
            </header>
            <StudentDashboard
              key={`discover-${dashboardKey}`}
              user={user}
              discoveryOnly
              initialEventId={deepLinkEventId}
              onClearInitialEvent={clearDeepLinkEvent}
            />
          </main>
        )}
        {activeSafePage === 'dashboard' && (
          isAdmin ? (
            <AdminDashboard key={dashboardKey} user={user} onNavigate={(target) => setPage(target as Page)} />
          ) : (
            <StudentDashboard
              key={dashboardKey}
              user={user}
              initialEventId={deepLinkEventId}
              onClearInitialEvent={clearDeepLinkEvent}
            />
          )
        )}
        {!isPendingAdmin && activeSafePage === 'social' && <SocialHubPage user={user} onUserUpdated={setUser} onOpenEvent={openEventInDiscovery} />}
        {activeSafePage === 'ai' && <AIAssistantPage user={user} onOpenEvent={openEventInDiscovery} />}
        {!isPendingAdmin && activeSafePage === 'notifications' && <NotificationsPage onUnreadChange={setUnreadCount} />}
        {activeSafePage === 'profile' && <ProfilePage user={user} onUserUpdated={setUser} onLogout={logout} onNavigate={(target) => setPage(target as Page)} />}
      </div>
    );
  };

  return (
    <>
      {renderMainContent()}
      <FloatingAiWidget user={user} onOpenEvent={openEventInDiscovery} />
    </>
  );
}
