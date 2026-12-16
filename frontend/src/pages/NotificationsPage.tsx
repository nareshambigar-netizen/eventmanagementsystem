import { useEffect, useState } from 'react';
import { Bell, CheckCheck, CheckCircle, RefreshCw } from 'lucide-react';
import { notificationsApi, type NotificationItem } from '../api/eventSphereApi';

export default function NotificationsPage({ onUnreadChange }: { onUnreadChange?: (count: number) => void }) {
  const [items, setItems] = useState<NotificationItem[]>([]);
  const [filter, setFilter] = useState<'ALL' | 'UNREAD'>('ALL');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const { data } = await notificationsApi.getAll();
      const sorted = [...(Array.isArray(data) ? data : [])].sort((a, b) => {
        const ta = new Date(a.createdAt || 0).getTime();
        const tb = new Date(b.createdAt || 0).getTime();
        return tb !== ta ? tb - ta : b.notificationId - a.notificationId;
      });
      setItems(sorted);
      onUnreadChange?.(sorted.filter((n) => n.notificationStatus === 'UNREAD').length);
    } catch (err: any) {
      setError(err.response?.data?.message || 'Could not load notifications.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    let live = true;
    notificationsApi.getAll().then(({ data }) => {
      if (!live) return;
      const sorted = [...(Array.isArray(data) ? data : [])].sort((a, b) => {
        const ta = new Date(a.createdAt || 0).getTime();
        const tb = new Date(b.createdAt || 0).getTime();
        return tb !== ta ? tb - ta : b.notificationId - a.notificationId;
      });
      setItems(sorted);
      onUnreadChange?.(sorted.filter((n) => n.notificationStatus === 'UNREAD').length);
    }).catch((err: any) => {
      if (live) setError(err.response?.data?.message || 'Could not load notifications.');
    }).finally(() => { if (live) setLoading(false); });
    return () => { live = false; };
  }, [onUnreadChange]);

  const markRead = async (id: number) => {
    try {
      await notificationsApi.markAsRead(id);
      const next = items.map((n) => (n.notificationId === id ? { ...n, notificationStatus: 'READ' } : n));
      setItems(next);
      onUnreadChange?.(next.filter((n) => n.notificationStatus === 'UNREAD').length);
    } catch {
      setError('Could not update notification status.');
    }
  };

  const markAllRead = async () => {
    try {
      await notificationsApi.markAllAsRead();
      const next = items.map((n) => ({ ...n, notificationStatus: 'READ' }));
      setItems(next);
      onUnreadChange?.(0);
    } catch {
      setError('Could not mark all notifications as read.');
    }
  };

  const unreadCount = items.filter((n) => n.notificationStatus === 'UNREAD').length;
  const visible = filter === 'UNREAD' ? items.filter((n) => n.notificationStatus === 'UNREAD') : items;

  return (
    <main className="app-page">
      <header className="dashboard-welcome">
        <div>
          <span className="app-eyebrow">ALERTS & UPDATES</span>
          <h1>Notifications</h1>
          <p>Stay up to date on registrations, approvals, payments, and community activity.</p>
        </div>
        <div className="welcome-ticket">
          <Bell size={20} />
          <span>
            Unread<br />
            <b>{unreadCount}</b>
          </span>
        </div>
      </header>

      <div className="es-tabs" style={{ justifyContent: 'space-between', alignItems: 'center' }}>
        <div style={{ display: 'flex', gap: '6px' }}>
          <button type="button" className={`es-tab ${filter === 'ALL' ? 'active' : ''}`} onClick={() => setFilter('ALL')}>
            All <span className="es-tab-badge">{items.length}</span>
          </button>
          <button type="button" className={`es-tab ${filter === 'UNREAD' ? 'active' : ''}`} onClick={() => setFilter('UNREAD')}>
            Unread <span className="es-tab-badge">{unreadCount}</span>
          </button>
        </div>
        <div style={{ display: 'flex', gap: '8px' }}>
          {unreadCount > 0 && (
            <button type="button" className="es-btn es-btn-yellow es-btn-sm" onClick={markAllRead}>
              <CheckCheck size={14} /> Mark all read
            </button>
          )}
          <button type="button" className="es-btn es-btn-outline es-btn-sm" onClick={load}>
            <RefreshCw size={14} /> Refresh
          </button>
        </div>
      </div>

      {error && <div className="es-notice es-notice-error">{error}</div>}

      {loading ? (
        <div className="es-card">Loading alerts...</div>
      ) : visible.length === 0 ? (
        <div className="empty-state">
          <span className="empty-icon"><Bell size={18} /></span>
          <h3>You are all caught up</h3>
          <p>{filter === 'UNREAD' ? 'No unread alerts right now.' : 'Notifications will appear here as events happen.'}</p>
        </div>
      ) : (
        <div className="registration-list">
          {visible.map((n) => {
            const unread = n.notificationStatus === 'UNREAD';
            return (
              <article
                key={n.notificationId}
                className="registration-card"
                style={{
                  borderColor: unread ? '#0D99FF' : '#DFE8EE',
                  background: unread ? '#F3FAFF' : '#FFFFFF',
                }}
              >
                <div className="registration-icon" style={{ background: unread ? '#FFD438' : '#EAF7FF', color: '#0F172A' }}>
                  <Bell size={17} />
                </div>
                <div>
                  <div style={{ display: 'flex', alignItems: 'center', gap: '8px', flexWrap: 'wrap' }}>
                    <span className={unread ? 'es-pill-yellow' : 'es-pill-blue'}>{n.notificationType || 'UPDATE'}</span>
                    {n.eventName && <small style={{ color: '#0877CC', fontWeight: 700 }}>{n.eventName}</small>}
                  </div>
                  <h3 style={{ marginTop: '6px' }}>{n.message}</h3>
                  <p>{n.createdAt ? new Date(n.createdAt).toLocaleString() : ''}</p>
                </div>
                {unread ? (
                  <button type="button" className="es-btn es-btn-primary es-btn-sm" onClick={() => markRead(n.notificationId)}>
                    <CheckCircle size={13} /> Mark read
                  </button>
                ) : (
                  <span className="status-pill">Read</span>
                )}
              </article>
            );
          })}
        </div>
      )}
    </main>
  );
}
