import { useEffect, useState } from 'react';
import { Bell, Compass, Home, LayoutDashboard, Menu, MessageSquare, Sparkles, UserRound, X } from 'lucide-react';

interface NavbarProps {
  user: { name?: string; role?: string; adminScope?: string };
  activePage: string;
  unreadCount?: number;
  onNavigate: (page: string) => void;
}

export default function Navbar({ user, activePage, unreadCount = 0, onNavigate }: NavbarProps) {
  const [drawerOpen, setDrawerOpen] = useState(false);

  const isAdmin = user.role?.toUpperCase().includes('ADMIN');
  const isApprovedAdmin = isAdmin && Boolean(user.adminScope && user.adminScope !== 'NONE');
  const isPendingAdmin = isAdmin && !isApprovedAdmin;
  const dashLabel = isPendingAdmin
    ? 'Approval Status'
    : isApprovedAdmin
      ? 'Admin Console'
      : 'Activity Hub';

  useEffect(() => {
    if (!drawerOpen) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setDrawerOpen(false);
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [drawerOpen]);

  const go = (target: string) => {
    setDrawerOpen(false);
    onNavigate(target);
  };

  const renderNavItems = () => (
    <>
      {!isPendingAdmin && (
        <>
          <button className={activePage === 'home' ? 'active' : ''} onClick={() => go('home')}><Home size={16} /><span>Home</span></button>
          <button className={activePage === 'discover' ? 'active' : ''} onClick={() => go('discover')}><Compass size={16} /><span>Discover</span></button>
        </>
      )}
      <button className={activePage === 'dashboard' ? 'active' : ''} onClick={() => go('dashboard')}><LayoutDashboard size={16} /><span>{dashLabel}</span></button>
      {!isPendingAdmin && (
        <button className={activePage === 'social' ? 'active' : ''} onClick={() => go('social')}><MessageSquare size={16} /><span>Community</span></button>
      )}
      <button className={activePage === 'ai' ? 'active' : ''} onClick={() => go('ai')}><Sparkles size={16} /><span>AI Guide</span></button>
      {!isPendingAdmin && (
        <button className={activePage === 'notifications' ? 'active' : ''} onClick={() => go('notifications')}>
          <Bell size={16} /><span>SphereNotification</span>{unreadCount > 0 ? <span className="es-tab-badge">{unreadCount}</span> : null}
        </button>
      )}
    </>
  );

  return (
    <>
      <nav className="event-nav" aria-label="Main navigation">
        <div className="event-nav-left">
          <button
            type="button"
            className="mobile-toolbar-toggle"
            aria-label={drawerOpen ? 'Hide toolbar' : 'Show toolbar'}
            aria-expanded={drawerOpen}
            onClick={() => setDrawerOpen((prev) => !prev)}
          >
            {drawerOpen ? <X size={19} /> : <Menu size={19} />}
          </button>
          <button className="event-nav-brand" onClick={() => go(isPendingAdmin ? 'dashboard' : 'home')}>
            <i><Sparkles size={17} /></i>
            <span>Event<em>Sphere</em></span>
          </button>
        </div>

        <div className="event-nav-links" style={{ flexWrap: 'wrap' }}>
          {renderNavItems()}
        </div>

        <div className="event-nav-user">
          <button
            className={activePage === 'profile' ? 'active' : ''}
            onClick={() => go('profile')}
            aria-label="Profile & Account"
            style={{ color: '#0877CC', background: activePage === 'profile' ? '#EAF7FF' : 'transparent' }}
          >
            <span className="nav-avatar">{user.name?.trim().slice(0, 1).toUpperCase() || 'E'}</span>
            <span>{user.name || 'Profile'}</span>
            <UserRound size={15} />
          </button>
        </div>
      </nav>

      {drawerOpen && (
        <div className="mobile-drawer-overlay" role="dialog" aria-modal="true" aria-label="Mobile navigation toolbar">
          <div className="mobile-drawer-backdrop" onClick={() => setDrawerOpen(false)} />
          <aside className="mobile-drawer">
            <div className="mobile-drawer-head">
              <div className="event-nav-brand">
                <i><Sparkles size={16} /></i>
                <span>Event<em>Sphere</em></span>
              </div>
              <button
                type="button"
                className="mobile-drawer-close"
                aria-label="Hide toolbar"
                onClick={() => setDrawerOpen(false)}
              >
                <X size={18} />
              </button>
            </div>
            <div className="mobile-drawer-links">
              {renderNavItems()}
            </div>
            <div className="mobile-drawer-footer">
              <button
                type="button"
                className={`mobile-drawer-profile ${activePage === 'profile' ? 'active' : ''}`}
                onClick={() => go('profile')}
              >
                <span className="nav-avatar">{user.name?.trim().slice(0, 1).toUpperCase() || 'E'}</span>
                <div style={{ textAlign: 'left', flex: 1 }}>
                  <strong>{user.name || 'Profile'}</strong>
                  <small>{isPendingAdmin ? 'Pending Admin' : isApprovedAdmin ? 'Admin' : 'Student'}</small>
                </div>
                <UserRound size={15} />
              </button>
            </div>
          </aside>
        </div>
      )}
    </>
  );
}
