import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react';
import {
  Building2,
  CalendarDays,
  CircleDollarSign,
  ClipboardList,
  Download,
  Edit3,
  Mail,
  MessageCircle,
  Plus,
  QrCode,
  RefreshCw,
  Search,
  Send,
  ShieldCheck,
  Trash2,
  Trophy,
  Upload,
  UsersRound,
  X,
} from 'lucide-react';
import {
  adminApi,
  aiApi,
  eventsApi,
  feedbackApi,
  profileApi,
  type EventItem,
  type PaymentItem,
  type RegistrationItem,
} from '../api/eventSphereApi';
import EventHubPanel from '../components/EventHubPanel';
import SkeletonLoader from '../components/SkeletonLoader';
import { defaultRegEnd, defaultRegStart, downloadCsv } from '../utils/eventUtils';

type User = {
  userId?: number;
  name?: string;
  email?: string;
  role?: string;
  adminScope?: string;
  adminApplicationStatus?: string;
  collegeName?: string;
  department?: string;
};

const emptyEventForm = () => ({
  eventName: '',
  description: '',
  venue: '',
  capacity: 100,
  eventType: 'FREE',
  registrationFee: 0,
  upiId: '',
  categoryId: '',
  organizerId: '',
  eventDate: '',
  startTime: '10:00',
  endTime: '13:00',
  registrationStart: defaultRegStart(),
  registrationEnd: defaultRegEnd(),
  allowGroupRegistration: false,
  maxGroupSize: 5,
  eventImage: '',
  organizerPhone: '',
});

export default function AdminDashboard({
  user,
  onNavigate,
}: {
  user: User;
  onNavigate?: (page: string) => void;
}) {
  const isApprovedAdmin = Boolean(user.adminScope && user.adminScope !== 'NONE');
  const isPendingAdmin = !isApprovedAdmin;

  const [tab, setTab] = useState<'events' | 'registrations' | 'payments' | 'users' | 'catalog' | 'comms'>('events');
  const [events, setEvents] = useState<EventItem[]>([]);
  const [registrations, setRegistrations] = useState<RegistrationItem[]>([]);
  const [payments, setPayments] = useState<PaymentItem[]>([]);
  const [refunds, setRefunds] = useState<PaymentItem[]>([]);
  const [users, setUsers] = useState<any[]>([]);
  const [adminApps, setAdminApps] = useState<any[]>([]);
  const [colleges, setColleges] = useState<any[]>([]);
  const [categories, setCategories] = useState<any[]>([]);
  const [organizers, setOrganizers] = useState<any[]>([]);
  const [emails, setEmails] = useState<any[]>([]);
  const [waMessages, setWaMessages] = useState<any[]>([]);
  const [feedbacks, setFeedbacks] = useState<any[]>([]);
  const [loading, setLoading] = useState(true);
  const [partialError, setPartialError] = useState('');
  const [notice, setNotice] = useState('');
  const [error, setError] = useState('');

  // Filters & Search
  const [eventSearch, setEventSearch] = useState('');
  const [eventStatusFilter, setEventStatusFilter] = useState('ALL');
  const [checkInCode, setCheckInCode] = useState('');
  const [regSearch, setRegSearch] = useState('');
  const [regCollegeFilter, setRegCollegeFilter] = useState('ALL');
  const [regStatusFilter, setRegStatusFilter] = useState('ALL');
  const [paymentView, setPaymentView] = useState<'ALL' | 'REFUNDS'>('ALL');
  const [paymentSearch, setPaymentSearch] = useState('');
  const [userSearch, setUserSearch] = useState('');
  const [emailStatusFilter, setEmailStatusFilter] = useState('ALL');
  const [feedbackEventFilter, setFeedbackEventFilter] = useState('ALL');

  // Event creation / edit / reschedule form
  const [showEventForm, setShowEventForm] = useState(false);
  const [editingEventId, setEditingEventId] = useState<number | null>(null);
  const [hubEvent, setHubEvent] = useState<EventItem | null>(null);
  const [rescheduleEvent, setRescheduleEvent] = useState<EventItem | null>(null);
  const [rescheduleForm, setRescheduleForm] = useState({
    eventDate: '',
    startTime: '10:00',
    endTime: '13:00',
    registrationStart: defaultRegStart(),
    registrationEnd: defaultRegEnd(),
    venue: '',
  });
  const [evForm, setEvForm] = useState(emptyEventForm);
  const bannerFileRef = useRef<HTMLInputElement | null>(null);

  // Catalog & Comms forms
  const [newCollege, setNewCollege] = useState({ collegeName: '', city: '', state: '', collegeType: 'Engineering' });
  const [collegeCsv, setCollegeCsv] = useState('');
  const [collegeSearch, setCollegeSearch] = useState('');
  const [newCategory, setNewCategory] = useState({ categoryName: '', description: '' });
  const [editingCatId, setEditingCatId] = useState<number | null>(null);
  const [newOrg, setNewOrg] = useState({ organizerName: '', email: '', mobile: '', organizationName: '' });
  const [editingOrgId, setEditingOrgId] = useState<number | null>(null);
  const [waForm, setWaForm] = useState({ userId: '', title: '', message: '' });
  const [testEmailRecipient, setTestEmailRecipient] = useState(user.email || '');

  const loadData = useCallback(async () => {
    if (isPendingAdmin) {
      setLoading(false);
      return;
    }
    setLoading(true);
    setError('');
    setPartialError('');
    try {
      const [evR, regR, payR, refR, usrR, appR, colR, catR, orgR, emR, waR, fbR] = await Promise.allSettled([
        adminApi.getAllEvents(),
        adminApi.getRegistrations(),
        adminApi.getPayments(),
        adminApi.getRefunds(),
        adminApi.getUsers(),
        adminApi.getAdminApplications(),
        eventsApi.getColleges(),
        eventsApi.getCategories(),
        adminApi.getOrganizers(),
        adminApi.getEmailDeliveries(),
        adminApi.getWhatsAppMessages(),
        feedbackApi.getAllAdmin(),
      ]);
      const failed: string[] = [];
      if (evR.status === 'fulfilled') setEvents(Array.isArray(evR.value.data) ? evR.value.data : []);
      else failed.push('events');
      if (regR.status === 'fulfilled') setRegistrations(Array.isArray(regR.value.data) ? regR.value.data : []);
      else failed.push('registrations');
      if (payR.status === 'fulfilled') setPayments(Array.isArray(payR.value.data) ? payR.value.data : []);
      else failed.push('payments');
      if (refR.status === 'fulfilled') setRefunds(Array.isArray(refR.value.data) ? refR.value.data : []);
      if (usrR.status === 'fulfilled') setUsers(Array.isArray(usrR.value.data) ? usrR.value.data : []);
      else failed.push('users');
      if (appR.status === 'fulfilled') setAdminApps(Array.isArray(appR.value.data) ? appR.value.data : []);
      if (colR.status === 'fulfilled') setColleges(Array.isArray(colR.value.data) ? colR.value.data : []);
      if (catR.status === 'fulfilled') setCategories(Array.isArray(catR.value.data) ? catR.value.data : []);
      if (orgR.status === 'fulfilled') setOrganizers(Array.isArray(orgR.value.data) ? orgR.value.data : []);
      if (emR.status === 'fulfilled') setEmails(Array.isArray(emR.value.data) ? emR.value.data : []);
      if (waR.status === 'fulfilled') setWaMessages(Array.isArray(waR.value.data) ? waR.value.data : []);
      if (fbR.status === 'fulfilled') setFeedbacks(Array.isArray(fbR.value.data) ? fbR.value.data : []);
      if (failed.length) setPartialError(`Some sections could not load: ${failed.join(', ')}.`);
    } catch (err: any) {
      setError(err.response?.data?.message || 'Could not load admin workspace.');
    } finally {
      setLoading(false);
    }
  }, [isPendingAdmin]);

  useEffect(() => {
    const timer = window.setTimeout(() => { void loadData(); }, 0);
    return () => window.clearTimeout(timer);
  }, [loadData]);

  const act = async (fn: () => Promise<any>, okMsg: string) => {
    setError('');
    setNotice('');
    try {
      await fn();
      setNotice(okMsg);
      await loadData();
      return true;
    } catch (err: any) {
      setError(err.response?.data?.message || 'Action failed.');
      return false;
    }
  };

  const openEditEvent = (ev: EventItem) => {
    setEditingEventId(ev.eventId);
    setEvForm({
      eventName: ev.eventName || '',
      description: ev.description || '',
      venue: ev.venue || '',
      capacity: ev.capacity || 100,
      eventType: (ev.eventType || 'FREE').toUpperCase(),
      registrationFee: Number(ev.registrationFee || 0),
      upiId: ev.upiId || '',
      categoryId: ev.categoryId ? String(ev.categoryId) : '',
      organizerId: ev.organizerId ? String(ev.organizerId) : '',
      eventDate: ev.eventDate || '',
      startTime: ev.startTime ? ev.startTime.slice(0, 5) : '10:00',
      endTime: ev.endTime ? ev.endTime.slice(0, 5) : '13:00',
      registrationStart: ev.registrationStart ? ev.registrationStart.slice(0, 16) : defaultRegStart(),
      registrationEnd: ev.registrationEnd ? ev.registrationEnd.slice(0, 16) : defaultRegEnd(ev.eventDate),
      allowGroupRegistration: Boolean(ev.allowGroupRegistration),
      maxGroupSize: ev.maxGroupSize || 5,
      eventImage: ev.eventImage || '',
      organizerPhone: ev.organizerPhone || '',
    });
    setShowEventForm(true);
  };

  const handleSaveEvent = async (e: FormEvent) => {
    e.preventDefault();
    const payload: any = {
      eventName: evForm.eventName.trim(),
      description: evForm.description.trim(),
      venue: evForm.venue.trim(),
      capacity: Number(evForm.capacity),
      eventType: evForm.eventType,
      registrationFee: evForm.eventType === 'PAID' ? Number(evForm.registrationFee) : 0,
      upiId: evForm.eventType === 'PAID' ? evForm.upiId.trim() : null,
      categoryId: Number(evForm.categoryId),
      organizerId: evForm.organizerId ? Number(evForm.organizerId) : undefined,
      eventDate: evForm.eventDate,
      startTime: `${evForm.startTime}:00`,
      endTime: `${evForm.endTime}:00`,
      registrationStart: evForm.registrationStart ? `${evForm.registrationStart}:00` : `${defaultRegStart()}:00`,
      registrationEnd: evForm.registrationEnd ? `${evForm.registrationEnd}:00` : `${defaultRegEnd(evForm.eventDate)}:00`,
      allowGroupRegistration: evForm.allowGroupRegistration,
      maxGroupSize: evForm.allowGroupRegistration ? Number(evForm.maxGroupSize) : 5,
      eventImage: evForm.eventImage || null,
      organizerPhone: evForm.organizerPhone || null,
    };
    const ok = await act(
      () =>
        editingEventId
          ? adminApi.updateEvent(editingEventId, payload)
          : adminApi.createEvent(payload),
      editingEventId
        ? 'Event updated successfully.'
        : 'Event created and published.'
    );
    if (ok) {
      setShowEventForm(false);
      setEditingEventId(null);
      setEvForm(emptyEventForm());
      if (bannerFileRef.current) bannerFileRef.current.value = '';
    }
  };

  if (loading) return <main className="app-page"><SkeletonLoader cards={4} /></main>;

  if (isPendingAdmin) {
    const rejected = user.adminApplicationStatus === 'REJECTED';
    return (
      <main className="app-page">
        <header className="dashboard-welcome admin-welcome">
          <div>
            <span className="app-eyebrow">ADMIN ACCOUNT STATUS</span>
            <h1>{rejected ? 'Admin Access Not Approved' : 'Waiting for Admin Permission'}</h1>
            <p>
              {rejected
                ? 'Your request for Administrator access was declined. You can review your profile or contact an approved administrator.'
                : 'Your Admin account has been created and is waiting for approval from an existing approved Administrator.'}
            </p>
          </div>
          <div className="welcome-ticket">
            <ShieldCheck size={22} />
            <span>
              Status<br />
              <b>{user.adminApplicationStatus || 'PENDING'}</b>
            </span>
          </div>
        </header>

        <section className="es-card" style={{ marginTop: '20px', display: 'grid', gap: '12px' }}>
          <h2 style={{ margin: 0, fontSize: '18px' }}>
            {rejected ? 'Restricted Access' : 'Please wait until an existing Admin approves your account'}
          </h2>
          <p style={{ margin: 0, fontSize: '13px', color: '#475569', lineHeight: 1.6 }}>
            Until permission is granted, admin console controls, events, registrations, payments, and community features remain locked.
            Right now you can update your <strong>Profile</strong> or ask basic questions in the <strong>AI Assistant</strong>.
          </p>
          <div style={{ display: 'flex', gap: '10px', flexWrap: 'wrap', marginTop: '4px' }}>
            <button type="button" className="es-btn es-btn-primary" onClick={() => onNavigate?.('profile')}>
              Open My Profile
            </button>
            <button type="button" className="es-btn es-btn-yellow" onClick={() => onNavigate?.('ai')}>
              Open AI Assistant
            </button>
          </div>
        </section>
      </main>
    );
  }

  const filteredEvents = events.filter((ev) => {
    const matchesQ = `${ev.eventName} ${ev.categoryName ?? ''} ${ev.venue ?? ''} ${ev.approvalCollegeName ?? ''} ${ev.approvalDepartment ?? ''}`
      .toLowerCase()
      .includes(eventSearch.toLowerCase());
    if (!matchesQ) return false;
    if (eventStatusFilter === 'ALL') return true;
    if (eventStatusFilter === 'PENDING') return ev.approvalStatus === 'PENDING';
    return (ev.eventStatus || '').toUpperCase() === eventStatusFilter;
  });

  const filteredRegs = registrations.filter((r) => {
    const matchesCollege = regCollegeFilter === 'ALL' || r.participantCollege === regCollegeFilter;
    const matchesStatus = regStatusFilter === 'ALL' || (r.registrationStatus || '').toUpperCase() === regStatusFilter;
    const matchesQ = `${r.participantName ?? ''} ${r.participantEmail ?? ''} ${r.ticketCode ?? ''} ${r.eventName ?? ''}`
      .toLowerCase()
      .includes(regSearch.toLowerCase());
    return matchesCollege && matchesStatus && matchesQ;
  });

  const collegeNames = [...new Set(registrations.map((r) => r.participantCollege).filter(Boolean))] as string[];
  const optedInUsers = users.filter((u) => u.whatsappOptIn && u.mobile);
  const totalRevenue = payments
    .filter((p) => p.paymentStatus === 'SUCCESS')
    .reduce((sum, p) => sum + Number(p.amount || 0), 0);
  const totalCapacity = events.reduce((sum, ev) => sum + Number(ev.capacity || 0), 0);
  const totalOccupied = events.reduce((sum, ev) => sum + Number(ev.registeredSeats || 0), 0);
  const occupancyPct = totalCapacity > 0 ? Math.round((totalOccupied / totalCapacity) * 100) : 0;

  const displayedPayments = (paymentView === 'REFUNDS' ? refunds : payments).filter((p) =>
    `${p.participantName ?? ''} ${p.participantEmail ?? ''} ${p.eventName ?? ''} ${p.razorpayPaymentId ?? ''}`
      .toLowerCase()
      .includes(paymentSearch.toLowerCase())
  );

  const filteredUsers = users.filter((u) =>
    `${u.name ?? ''} ${u.email ?? ''} ${u.collegeName ?? ''} ${u.role ?? ''}`.toLowerCase().includes(userSearch.toLowerCase())
  );

  const filteredColleges = colleges.filter((c) =>
    `${c.collegeName ?? ''} ${c.city ?? ''} ${c.state ?? ''}`.toLowerCase().includes(collegeSearch.toLowerCase())
  );

  const filteredEmails = emails.filter((em) => emailStatusFilter === 'ALL' || (em.status || '').toUpperCase() === emailStatusFilter);

  const feedbackEvents = [...new Set(feedbacks.map((f) => f.eventName).filter(Boolean))] as string[];
  const filteredFeedbacks = feedbacks.filter((f) => feedbackEventFilter === 'ALL' || f.eventName === feedbackEventFilter);

  return (
    <main className="app-page">
      <header className="dashboard-welcome admin-welcome">
        <div>
          <span className="app-eyebrow">EVENTSPHERE CONTROL ROOM</span>
          <h1>Admin Console</h1>
          <p>
            {user.collegeName ? `${user.collegeName}${user.department ? ` · ${user.department}` : ''} — ` : ''}
            Full operational control over events, participants, payments, users, catalog, and communications.
          </p>
        </div>
        <div style={{ display: 'flex', gap: '8px' }}>
          <button
            type="button"
            className="es-btn es-btn-primary"
            onClick={() => {
              setTab('events');
              setEditingEventId(null);
              setEvForm(emptyEventForm());
              setShowEventForm(!showEventForm);
            }}
          >
            <Plus size={14} /> New Event
          </button>
          <button type="button" className="es-btn es-btn-outline" onClick={loadData} title="Refresh all data"><RefreshCw size={14} /></button>
        </div>
      </header>

      <section className="dashboard-stats">
        <div className="stat-card"><span>Total events ({occupancyPct}% filled)</span><strong>{events.length}</strong><CalendarDays /></div>
        <div className="stat-card"><span>Registrations</span><strong>{registrations.length}</strong><UsersRound /></div>
        <div className="stat-card"><span>Verified revenue</span><strong>₹{totalRevenue.toLocaleString('en-IN')}</strong><CircleDollarSign /></div>
        <div className="stat-card"><span>Pending approvals</span><strong>{events.filter((e) => e.approvalStatus === 'PENDING').length + adminApps.length}</strong><ClipboardList /></div>
      </section>

      <div className="es-tabs">
        {([
          ['events', 'Events', events.length],
          ['registrations', 'Check-In & Participants', registrations.length],
          ['payments', 'Payments & Refunds', refunds.length],
          ['users', 'Users & Access', adminApps.length],
          ['catalog', 'Colleges & Catalog', colleges.length],
          ['comms', 'Comms & Feedback', emails.length],
        ] as const).map(([id, label, count]) => (
          <button key={id} type="button" className={`es-tab ${tab === id ? 'active' : ''}`} onClick={() => setTab(id)}>
            {label} <span className="es-tab-badge">{count}</span>
          </button>
        ))}
      </div>

      {partialError && (
        <div className="es-notice es-notice-warn">
          <span>{partialError}</span>
          <button type="button" className="es-btn es-btn-outline es-btn-sm" onClick={loadData}><RefreshCw size={12} /> Retry</button>
        </div>
      )}
      {notice && <div className="es-notice es-notice-success">{notice}</div>}
      {error && <div className="es-notice es-notice-error">{error}</div>}

      {tab === 'events' && (
        <>
          {showEventForm && (
            <form className="es-card" onSubmit={handleSaveEvent} style={{ marginBottom: '18px' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '12px' }}>
                <h3 style={{ margin: 0 }}>{editingEventId ? `Edit Event #${editingEventId}` : 'Create Platform Event'}</h3>
                <button type="button" className="es-btn es-btn-outline es-btn-sm" onClick={() => { setShowEventForm(false); setEditingEventId(null); }}><X size={13} /></button>
              </div>
              <div className="es-form-grid">
                <label className="es-field">Event Name<input className="es-input" required value={evForm.eventName} onChange={(e) => setEvForm({ ...evForm, eventName: e.target.value })} /></label>
                <label className="es-field">Venue<input className="es-input" required value={evForm.venue} onChange={(e) => setEvForm({ ...evForm, venue: e.target.value })} /></label>
                <label className="es-field">Category
                  <select className="es-select" required value={evForm.categoryId} onChange={(e) => setEvForm({ ...evForm, categoryId: e.target.value })}>
                    <option value="">Select category</option>
                    {categories.map((c) => <option key={c.categoryId} value={c.categoryId}>{c.categoryName}</option>)}
                  </select>
                </label>
                <label className="es-field">Organizer
                  <select className="es-select" value={evForm.organizerId} onChange={(e) => setEvForm({ ...evForm, organizerId: e.target.value })}>
                    <option value="">Default (My Admin Profile)</option>
                    {organizers.map((o) => <option key={o.organizerId} value={o.organizerId}>{o.organizerName}</option>)}
                  </select>
                </label>
                <label className="es-field">Capacity<input type="number" min={1} className="es-input" required value={evForm.capacity} onChange={(e) => setEvForm({ ...evForm, capacity: Number(e.target.value) })} /></label>
                <label className="es-field">
                  Event Date
                  <input
                    type="date"
                    className="es-input"
                    required
                    value={evForm.eventDate}
                    onChange={(e) => {
                      const nextDate = e.target.value;
                      setEvForm((p) => ({ ...p, eventDate: nextDate, registrationEnd: nextDate ? defaultRegEnd(nextDate) : p.registrationEnd }));
                    }}
                  />
                </label>
                <label className="es-field">Start Time<input type="time" className="es-input" required value={evForm.startTime} onChange={(e) => setEvForm({ ...evForm, startTime: e.target.value })} /></label>
                <label className="es-field">End Time<input type="time" className="es-input" required value={evForm.endTime} onChange={(e) => setEvForm({ ...evForm, endTime: e.target.value })} /></label>
                <label className="es-field">Registration Opens<input type="datetime-local" className="es-input" required value={evForm.registrationStart} onChange={(e) => setEvForm({ ...evForm, registrationStart: e.target.value })} /></label>
                <label className="es-field">Registration Closes<input type="datetime-local" className="es-input" required value={evForm.registrationEnd} onChange={(e) => setEvForm({ ...evForm, registrationEnd: e.target.value })} /></label>
                <label className="es-field">Type
                  <select className="es-select" value={evForm.eventType} onChange={(e) => setEvForm({ ...evForm, eventType: e.target.value })}>
                    <option value="FREE">FREE</option><option value="PAID">PAID</option>
                  </select>
                </label>
                <label className="es-field">Helpline Phone<input className="es-input" value={evForm.organizerPhone} onChange={(e) => setEvForm({ ...evForm, organizerPhone: e.target.value })} /></label>
                <label className="es-field" style={{ justifyContent: 'flex-end' }}>
                  <span style={{ display: 'flex', gap: '8px', alignItems: 'center' }}>
                    <input type="checkbox" checked={evForm.allowGroupRegistration} onChange={(e) => setEvForm({ ...evForm, allowGroupRegistration: e.target.checked })} />
                    Allow Group / Team Registration
                  </span>
                </label>
                {evForm.allowGroupRegistration && (
                  <label className="es-field">Max Team Size<input type="number" min={2} max={20} className="es-input" value={evForm.maxGroupSize} onChange={(e) => setEvForm({ ...evForm, maxGroupSize: Number(e.target.value) })} /></label>
                )}
                {evForm.eventType === 'PAID' && (
                  <>
                    <label className="es-field">Fee (INR)<input type="number" min={1} className="es-input" required value={evForm.registrationFee} onChange={(e) => setEvForm({ ...evForm, registrationFee: Number(e.target.value) })} /></label>
                    <label className="es-field">Event UPI ID<input className="es-input" required value={evForm.upiId} onChange={(e) => setEvForm({ ...evForm, upiId: e.target.value })} placeholder="events@upi" /></label>
                  </>
                )}
                <div className="es-field span-2">
                  <span>Banner Image (optional)</span>
                  <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', alignItems: 'center' }}>
                    <input
                      ref={bannerFileRef}
                      type="file"
                      accept="image/*"
                      className="es-input"
                      style={{ flex: 1, minWidth: '210px' }}
                      onChange={async (e) => {
                        const f = e.target.files?.[0];
                        if (!f) return;
                        try {
                          const { data } = await profileApi.uploadMedia(f);
                          setEvForm((p) => ({ ...p, eventImage: data.secureUrl || data.url || '' }));
                          setNotice('Poster uploaded! Analyzing poster details...');
                          try {
                            const { data: parsed } = await aiApi.parsePoster(f);
                            setEvForm((p) => ({
                              ...p,
                              eventName: parsed.eventName || p.eventName,
                              description: parsed.description || p.description,
                              venue: parsed.venue || p.venue,
                              eventDate: parsed.eventDate || p.eventDate,
                              startTime: parsed.startTime || p.startTime,
                              endTime: parsed.endTime || p.endTime,
                              eventType: parsed.eventType === 'PAID' ? 'PAID' : p.eventType,
                              registrationFee: parsed.registrationFee ? Number(parsed.registrationFee) : p.registrationFee,
                              organizerPhone: parsed.organizerPhone || p.organizerPhone,
                            }));
                            setNotice('Poster uploaded and event details auto-filled!');
                          } catch {
                            setNotice('Banner image uploaded.');
                          }
                        } catch {
                          setError('Image upload unavailable.');
                        }
                      }}
                    />
                    {evForm.eventImage && (
                      <button
                        type="button"
                        className="es-btn es-btn-danger es-btn-sm"
                        onClick={() => {
                          setEvForm((p) => ({ ...p, eventImage: '' }));
                          if (bannerFileRef.current) bannerFileRef.current.value = '';
                          setNotice('Banner image removed.');
                        }}
                      >
                        <Trash2 size={13} /> Delete Banner Image
                      </button>
                    )}
                  </div>
                  {evForm.eventImage && (
                    <img
                      src={evForm.eventImage}
                      alt="Preview"
                      style={{ marginTop: '8px', maxHeight: '220px', width: '100%', borderRadius: '10px', objectFit: 'contain', background: '#F8FAFC' }}
                    />
                  )}
                </div>
                <label className="es-field span-2">Description<textarea className="es-textarea" rows={2} required value={evForm.description} onChange={(e) => setEvForm({ ...evForm, description: e.target.value })} /></label>
              </div>
              <div style={{ marginTop: '12px', display: 'flex', gap: '8px' }}>
                <button type="submit" className="es-btn es-btn-primary">{editingEventId ? 'Save Changes' : 'Create Event'}</button>
                <button type="button" className="es-btn es-btn-outline" onClick={() => { setShowEventForm(false); setEditingEventId(null); }}>Cancel</button>
              </div>
            </form>
          )}

          <section className="admin-panel">
            <div style={{ display: 'flex', gap: '10px', flexWrap: 'wrap', justifyContent: 'space-between', marginBottom: '14px' }}>
              <div style={{ display: 'flex', gap: '8px', alignItems: 'center', flex: 1, minWidth: '220px' }}>
                <Search size={15} color="#64748B" />
                <input className="es-input" style={{ maxWidth: '280px' }} value={eventSearch} onChange={(e) => setEventSearch(e.target.value)} placeholder="Search events, category, venue..." />
              </div>
              <select className="es-select" style={{ width: '200px' }} value={eventStatusFilter} onChange={(e) => setEventStatusFilter(e.target.value)}>
                <option value="ALL">All Statuses</option>
                <option value="PENDING">Pending Approval</option>
                <option value="UPCOMING">Upcoming</option>
                <option value="ONGOING">Ongoing</option>
                <option value="COMPLETED">Completed</option>
                <option value="CANCELLED">Cancelled</option>
              </select>
            </div>
            <div className="admin-table-wrap">
              <table className="admin-table">
                <thead><tr><th>Event</th><th>Date & Venue</th><th>Seats</th><th>Status</th><th>Actions</th></tr></thead>
                <tbody>
                  {filteredEvents.map((ev) => (
                    <tr key={ev.eventId}>
                      <td>
                        <b>{ev.eventName}</b>
                        <small>
                          {ev.categoryName || 'General'} · {ev.eventType}{ev.registrationFee ? ` (₹${ev.registrationFee})` : ''}
                          {ev.approvalCollegeName && ev.approvalDepartment ? ` · ${ev.approvalCollegeName} (${ev.approvalDepartment})` : ''}
                        </small>
                      </td>
                      <td>{ev.eventDate || 'TBA'}<small>{ev.venue || 'TBA'}</small></td>
                      <td>{ev.registeredSeats || 0} / {ev.capacity || 0}</td>
                      <td>
                        <div style={{ display: 'grid', gap: '4px' }}>
                          <span className="es-pill-yellow">{ev.approvalStatus || 'APPROVED'}</span>
                          <select
                            className="es-select"
                            style={{ padding: '4px 8px', fontSize: '10px' }}
                            value={ev.eventStatus || 'UPCOMING'}
                            onChange={(e) => act(() => adminApi.setEventStatus(ev.eventId, e.target.value), `Event status updated to ${e.target.value}.`)}
                          >
                            <option value="UPCOMING">UPCOMING</option>
                            <option value="ONGOING">ONGOING</option>
                            <option value="COMPLETED">COMPLETED</option>
                            <option value="DRAFT">DRAFT</option>
                          </select>
                        </div>
                      </td>
                      <td style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
                        <button type="button" className="es-btn es-btn-yellow es-btn-sm" onClick={() => setHubEvent(ev)}>
                          <Trophy size={12} /> Hub &amp; Comp
                        </button>
                        <button type="button" className="es-btn es-btn-outline es-btn-sm" onClick={() => openEditEvent(ev)}>
                          <Edit3 size={12} /> Edit
                        </button>
                        <button
                          type="button"
                          className="es-btn es-btn-outline es-btn-sm"
                          onClick={() => {
                            setRescheduleEvent(ev);
                            setRescheduleForm({
                              eventDate: ev.eventDate || '',
                              startTime: ev.startTime ? ev.startTime.slice(0, 5) : '10:00',
                              endTime: ev.endTime ? ev.endTime.slice(0, 5) : '13:00',
                              registrationStart: ev.registrationStart ? ev.registrationStart.slice(0, 16) : defaultRegStart(),
                              registrationEnd: ev.registrationEnd ? ev.registrationEnd.slice(0, 16) : defaultRegEnd(ev.eventDate),
                              venue: ev.venue || '',
                            });
                          }}
                        >
                          <CalendarDays size={12} /> Reschedule
                        </button>
                        {ev.approvalStatus === 'PENDING' && (
                          <>
                            <button type="button" className="es-btn es-btn-primary es-btn-sm" onClick={() => act(() => adminApi.approveEvent(ev.eventId), 'Event approved.')}>Approve</button>
                            <button type="button" className="es-btn es-btn-danger es-btn-sm" onClick={() => {
                              const r = window.prompt('Rejection reason:');
                              if (r) act(() => adminApi.rejectEvent(ev.eventId, r), 'Event rejected.');
                            }}>Reject</button>
                          </>
                        )}
                        {ev.eventStatus !== 'CANCELLED' && (
                          <button type="button" className="es-btn es-btn-danger es-btn-sm" onClick={() => {
                            const r = window.prompt('Cancellation reason:');
                            if (r !== null) act(() => adminApi.cancelEvent(ev.eventId, r || 'Cancelled by admin'), 'Event cancelled.');
                          }}>Cancel</button>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </section>
        </>
      )}

      {tab === 'registrations' && (
        <section className="es-card">
          <div style={{ display: 'flex', gap: '10px', flexWrap: 'wrap', justifyContent: 'space-between', marginBottom: '16px' }}>
            <div style={{ display: 'flex', gap: '8px', alignItems: 'center', flexWrap: 'wrap' }}>
              <input className="es-input" style={{ width: '210px' }} value={checkInCode} onChange={(e) => setCheckInCode(e.target.value)} placeholder="Scan / enter ticket code" />
              <button type="button" className="es-btn es-btn-primary" onClick={() => act(() => adminApi.checkIn(checkInCode), 'Participant checked in!')}>
                <QrCode size={14} /> Check-In
              </button>
            </div>
            <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
              <input className="es-input" style={{ width: '200px' }} value={regSearch} onChange={(e) => setRegSearch(e.target.value)} placeholder="Filter name, email, event..." />
              <select className="es-select" style={{ width: '170px' }} value={regCollegeFilter} onChange={(e) => setRegCollegeFilter(e.target.value)}>
                <option value="ALL">All Colleges</option>
                {collegeNames.map((c) => <option key={c} value={c}>{c}</option>)}
              </select>
              <select className="es-select" style={{ width: '150px' }} value={regStatusFilter} onChange={(e) => setRegStatusFilter(e.target.value)}>
                <option value="ALL">All Statuses</option>
                <option value="REGISTERED">REGISTERED</option>
                <option value="PAYMENT_PENDING">PAYMENT_PENDING</option>
                <option value="CANCELLED">CANCELLED</option>
              </select>
              <button
                type="button"
                className="es-btn es-btn-outline es-btn-sm"
                onClick={() =>
                  downloadCsv(
                    'eventsphere-registrations.csv',
                    ['ID', 'Participant', 'Email', 'Mobile', 'College', 'Event', 'Ticket Code', 'Status', 'Checked In'],
                    filteredRegs.map((r) => [
                      r.registrationId,
                      r.participantName,
                      r.participantEmail,
                      r.participantMobile,
                      r.participantCollege,
                      r.eventName,
                      r.ticketCode,
                      r.registrationStatus,
                      r.checkedInAt || '',
                    ])
                  )
                }
              >
                <Download size={13} /> CSV
              </button>
            </div>
          </div>
          <div className="admin-table-wrap">
            <table className="admin-table">
              <thead><tr><th>Participant</th><th>Event</th><th>College</th><th>Ticket</th><th>Status</th><th>Actions</th></tr></thead>
              <tbody>
                {filteredRegs.map((r) => (
                  <tr key={r.registrationId}>
                    <td><b>{r.participantName}</b><small>{r.participantEmail}</small></td>
                    <td>{r.eventName}{r.isGroupRegistration && r.teamName ? <small>Team: {r.teamName} ({r.teamSize})</small> : null}</td>
                    <td>{r.participantCollege || '-'}</td>
                    <td><code>{r.ticketCode || '-'}</code><small>{r.checkedInAt ? 'Checked in' : r.ticketStatus}</small></td>
                    <td><span className="es-pill-blue">{r.registrationStatus}</span></td>
                    <td style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
                      {r.registrationStatus === 'REGISTERED' && !r.checkedInAt && r.ticketCode && r.ticketStatus !== 'REVOKED' && (
                        <button type="button" className="es-btn es-btn-primary es-btn-sm" onClick={() => act(() => adminApi.checkIn(r.ticketCode!), `Checked in ${r.participantName}!`)}>
                          Check In
                        </button>
                      )}
                      <button type="button" className="es-btn es-btn-outline es-btn-sm" onClick={() => act(() => adminApi.revokeTicket(r.registrationId), 'Ticket revoked.')}>Revoke</button>
                      <button type="button" className="es-btn es-btn-danger es-btn-sm" onClick={() => act(() => adminApi.cancelRegistration(r.registrationId), 'Registration cancelled.')}>Cancel</button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}

      {tab === 'payments' && (
        <section className="es-card">
          <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '10px', marginBottom: '14px', alignItems: 'center' }}>
            <div style={{ display: 'flex', gap: '8px', alignItems: 'center' }}>
              <button type="button" className={`es-btn es-btn-sm ${paymentView === 'ALL' ? 'es-btn-primary' : 'es-btn-outline'}`} onClick={() => setPaymentView('ALL')}>
                All Payments ({payments.length})
              </button>
              <button type="button" className={`es-btn es-btn-sm ${paymentView === 'REFUNDS' ? 'es-btn-yellow' : 'es-btn-outline'}`} onClick={() => setPaymentView('REFUNDS')}>
                Refund Queue ({refunds.length})
              </button>
            </div>
            <div style={{ display: 'flex', gap: '8px' }}>
              <input className="es-input" style={{ width: '220px' }} value={paymentSearch} onChange={(e) => setPaymentSearch(e.target.value)} placeholder="Search participant, event, txn..." />
              <button
                type="button"
                className="es-btn es-btn-outline es-btn-sm"
                onClick={() =>
                  downloadCsv(
                    'eventsphere-payments.csv',
                    ['ID', 'Participant', 'Email', 'Event', 'Amount', 'Status', 'Refund Status', 'Razorpay Payment ID', 'Refund Txn ID'],
                    displayedPayments.map((p) => [
                      p.paymentId,
                      p.participantName,
                      p.participantEmail,
                      p.eventName,
                      p.amount,
                      p.paymentStatus,
                      p.refundStatus || 'NONE',
                      p.razorpayPaymentId || '',
                      p.refundTransactionId || '',
                    ])
                  )
                }
              >
                <Download size={13} /> CSV
              </button>
            </div>
          </div>
          <div className="admin-table-wrap">
            <table className="admin-table">
              <thead><tr><th>ID</th><th>Participant</th><th>Amount</th><th>Payment</th><th>Refund</th><th>Actions</th></tr></thead>
              <tbody>
                {displayedPayments.map((p) => (
                  <tr key={p.paymentId}>
                    <td>#{p.paymentId}</td>
                    <td><b>{p.participantName || p.participantEmail || 'Student'}</b><small>{p.eventName}{p.razorpayPaymentId ? ` · ${p.razorpayPaymentId}` : ''}</small></td>
                    <td>₹{p.amount}</td>
                    <td><span className="es-pill-blue">{p.paymentStatus}</span></td>
                    <td>
                      <span className="es-pill-yellow">{p.refundStatus || 'NONE'}</span>
                      {p.refundReason && <small>{p.refundReason}</small>}
                    </td>
                    <td style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
                      {p.refundStatus === 'REQUESTED' && (
                        <button type="button" className="es-btn es-btn-primary es-btn-sm" onClick={() => act(() => adminApi.processRefund(p.paymentId), 'Refund marked PROCESSING.')}>Process</button>
                      )}
                      {p.refundStatus === 'PROCESSING' && (
                        <>
                          <button type="button" className="es-btn es-btn-yellow es-btn-sm" onClick={() => {
                            const txn = window.prompt('Enter bank/Razorpay refund transaction ID (optional):', p.refundTransactionId || '');
                            if (txn !== null) act(() => adminApi.completeRefund(p.paymentId, txn.trim() || p.refundTransactionId || 'COMPLETED'), 'Refund completed.');
                          }}>Complete</button>
                          <button type="button" className="es-btn es-btn-danger es-btn-sm" onClick={() => {
                            const reason = window.prompt('Rejection reason:');
                            if (reason) act(() => adminApi.rejectRefund(p.paymentId, reason), 'Refund rejected.');
                          }}>Reject</button>
                        </>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}

      {tab === 'users' && (
        <div style={{ display: 'grid', gap: '18px' }}>
          <section className="es-card">
            <h3 style={{ marginTop: 0, display: 'flex', alignItems: 'center', gap: '8px' }}><ShieldCheck size={17} color="#0D99FF" /> Pending College Admin Applications ({adminApps.length})</h3>
            {adminApps.length === 0 ? <p style={{ fontSize: '12px', color: '#64748B' }}>No pending applications.</p> : (
              <div className="registration-list">
                {adminApps.map((u) => (
                  <article key={u.userId} className="registration-card">
                    <div className="registration-icon"><ShieldCheck size={16} /></div>
                    <div><h3>{u.name}</h3><p>{u.email} · {u.collegeName} · {u.department}</p></div>
                    <button type="button" className="es-btn es-btn-primary es-btn-sm" onClick={() => act(() => adminApi.approveAdminApp(u.userId), 'College admin approved.')}>Approve</button>
                    <button type="button" className="es-btn es-btn-danger es-btn-sm" onClick={() => act(() => adminApi.rejectAdminApp(u.userId), 'Application rejected.')}>Reject</button>
                  </article>
                ))}
              </div>
            )}
          </section>

          <section className="es-card">
            <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '10px', marginBottom: '12px', alignItems: 'center' }}>
              <h3 style={{ margin: 0 }}>Platform Users ({filteredUsers.length})</h3>
              <input className="es-input" style={{ width: '240px' }} value={userSearch} onChange={(e) => setUserSearch(e.target.value)} placeholder="Search name, email, college..." />
            </div>
            <div className="admin-table-wrap">
              <table className="admin-table">
                <thead><tr><th>Name</th><th>Email</th><th>Role / Scope</th><th>Status</th><th>Action</th></tr></thead>
                <tbody>
                  {filteredUsers.map((u) => (
                    <tr key={u.userId}>
                      <td><b>{u.name}</b><small>{u.collegeName || '-'}</small></td>
                      <td>{u.email}</td>
                      <td>
                        <div style={{ display: 'flex', gap: '6px', alignItems: 'center' }}>
                          <select
                            className="es-select"
                            style={{ padding: '4px 8px', fontSize: '10px', width: '110px' }}
                            value={u.role}
                            disabled={u.userId === user.userId}
                            onChange={(e) => act(() => adminApi.assignUserRole(u.userId, e.target.value), `Updated role for ${u.name}.`)}
                          >
                            <option value="STUDENT">STUDENT</option>
                            <option value="ADMIN">ADMIN</option>
                          </select>
                          <small>{u.adminScope || 'NONE'}</small>
                        </div>
                      </td>
                      <td><span className="es-pill-blue">{u.accountStatus}</span></td>
                      <td style={{ display: 'flex', gap: '6px' }}>
                        {u.accountStatus === 'BLOCKED' ? (
                          <button type="button" className="es-btn es-btn-primary es-btn-sm" onClick={() => act(() => adminApi.activateUser(u.userId), 'User activated.')}>Activate</button>
                        ) : (
                          <button type="button" className="es-btn es-btn-danger es-btn-sm" disabled={u.userId === user.userId} onClick={() => act(() => adminApi.blockUser(u.userId), 'User blocked.')}>Block</button>
                        )}
                        <button
                          type="button"
                          className="es-btn es-btn-outline es-btn-sm"
                          disabled={u.userId === user.userId}
                          onClick={() => {
                            if (window.confirm(`Delete account ${u.email}?`)) {
                              void act(() => adminApi.deleteUser(u.userId), 'User deleted.');
                            }
                          }}
                        >
                          <Trash2 size={12} />
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </section>
        </div>
      )}

      {tab === 'catalog' && (
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(320px, 1fr))', gap: '18px' }}>
          <section className="es-card">
            <h3 style={{ marginTop: 0, display: 'flex', alignItems: 'center', gap: '8px' }}><Building2 size={17} color="#0D99FF" /> Colleges ({colleges.length})</h3>
            <form onSubmit={async (e) => { e.preventDefault(); const ok = await act(() => adminApi.createCollege(newCollege), 'College added.'); if (ok) setNewCollege({ collegeName: '', city: '', state: '', collegeType: 'Engineering' }); }} style={{ display: 'grid', gap: '8px', marginBottom: '12px' }}>
              <input className="es-input" placeholder="College Name" required value={newCollege.collegeName} onChange={(e) => setNewCollege({ ...newCollege, collegeName: e.target.value })} />
              <div style={{ display: 'flex', gap: '8px' }}>
                <input className="es-input" placeholder="City" value={newCollege.city} onChange={(e) => setNewCollege({ ...newCollege, city: e.target.value })} />
                <input className="es-input" placeholder="State" value={newCollege.state} onChange={(e) => setNewCollege({ ...newCollege, state: e.target.value })} />
              </div>
              <button type="submit" className="es-btn es-btn-primary es-btn-sm">Add College</button>
            </form>
            <input className="es-input" style={{ marginBottom: '8px' }} placeholder="Filter colleges..." value={collegeSearch} onChange={(e) => setCollegeSearch(e.target.value)} />
            <div style={{ maxHeight: '220px', overflowY: 'auto', display: 'grid', gap: '6px', marginBottom: '14px' }}>
              {filteredColleges.map((c) => (
                <div key={c.collegeId} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', fontSize: '12px', padding: '6px 0', borderBottom: '1px solid #F1F5F9', gap: '6px' }}>
                  <span>{c.collegeName} <small style={{ color: '#64748B' }}>{[c.city, c.state].filter(Boolean).join(', ')}</small></span>
                  <div style={{ display: 'flex', gap: '4px' }}>
                    <button type="button" className="es-btn es-btn-outline es-btn-sm" onClick={() => act(() => adminApi.setCollegeActive(c.collegeId, c.active === false), 'College updated.')}>
                      {c.active === false ? 'Enable' : 'Disable'}
                    </button>
                    <button type="button" className="es-btn es-btn-danger es-btn-sm" onClick={() => { if (window.confirm(`Delete ${c.collegeName}?`)) void act(() => adminApi.deleteCollege(c.collegeId), 'College deleted.'); }}>
                      <Trash2 size={12} />
                    </button>
                  </div>
                </div>
              ))}
            </div>
            <details>
              <summary style={{ fontSize: '12px', fontWeight: 700, cursor: 'pointer', color: '#0877CC' }}><Upload size={12} style={{ verticalAlign: 'middle' }} /> Bulk CSV Import</summary>
              <form onSubmit={async (e) => { e.preventDefault(); const ok = await act(() => adminApi.importCollegesCsv(collegeCsv), 'Colleges CSV imported.'); if (ok) setCollegeCsv(''); }} style={{ display: 'grid', gap: '8px', marginTop: '8px' }}>
                <textarea className="es-textarea" rows={3} value={collegeCsv} onChange={(e) => setCollegeCsv(e.target.value)} placeholder="collegeName,city,state,collegeType" required />
                <button type="submit" className="es-btn es-btn-yellow es-btn-sm">Import CSV</button>
              </form>
            </details>
          </section>

          <section className="es-card">
            <h3 style={{ marginTop: 0 }}>Categories ({categories.length})</h3>
            <form
              onSubmit={async (e) => {
                e.preventDefault();
                const ok = await act(
                  () => (editingCatId ? adminApi.updateCategory(editingCatId, newCategory) : adminApi.createCategory(newCategory)),
                  editingCatId ? 'Category updated.' : 'Category added.'
                );
                if (ok) { setNewCategory({ categoryName: '', description: '' }); setEditingCatId(null); }
              }}
              style={{ display: 'grid', gap: '8px', marginBottom: '12px' }}
            >
              <div style={{ display: 'flex', gap: '8px' }}>
                <input className="es-input" placeholder="Category Name" required value={newCategory.categoryName} onChange={(e) => setNewCategory({ ...newCategory, categoryName: e.target.value })} />
                <button type="submit" className="es-btn es-btn-yellow es-btn-sm">{editingCatId ? 'Update' : 'Add'}</button>
                {editingCatId && <button type="button" className="es-btn es-btn-outline es-btn-sm" onClick={() => { setEditingCatId(null); setNewCategory({ categoryName: '', description: '' }); }}>Cancel</button>}
              </div>
              <input className="es-input" placeholder="Description (optional)" value={newCategory.description} onChange={(e) => setNewCategory({ ...newCategory, description: e.target.value })} />
            </form>
            <div style={{ maxHeight: '180px', overflowY: 'auto', display: 'grid', gap: '6px', marginBottom: '18px' }}>
              {categories.map((c) => (
                <div key={c.categoryId} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', fontSize: '12px', padding: '6px 0', borderBottom: '1px solid #F1F5F9', gap: '6px' }}>
                  <span><b>{c.categoryName}</b></span>
                  <div style={{ display: 'flex', gap: '4px' }}>
                    <button type="button" className="es-btn es-btn-outline es-btn-sm" onClick={() => { setEditingCatId(c.categoryId); setNewCategory({ categoryName: c.categoryName || '', description: c.description || '' }); }}>Edit</button>
                    <button type="button" className="es-btn es-btn-danger es-btn-sm" onClick={() => { if (window.confirm(`Delete category ${c.categoryName}?`)) void act(() => adminApi.deleteCategory(c.categoryId), 'Category deleted.'); }}>
                      <Trash2 size={12} />
                    </button>
                  </div>
                </div>
              ))}
            </div>

            <h3 style={{ marginTop: 0 }}>Organizers ({organizers.length})</h3>
            <form
              onSubmit={async (e) => {
                e.preventDefault();
                const ok = await act(
                  () => (editingOrgId ? adminApi.updateOrganizer(editingOrgId, newOrg) : adminApi.createOrganizer(newOrg)),
                  editingOrgId ? 'Organizer updated.' : 'Organizer added.'
                );
                if (ok) { setNewOrg({ organizerName: '', email: '', mobile: '', organizationName: '' }); setEditingOrgId(null); }
              }}
              style={{ display: 'grid', gap: '8px', marginBottom: '12px' }}
            >
              <input className="es-input" placeholder="Organizer Name" required value={newOrg.organizerName} onChange={(e) => setNewOrg({ ...newOrg, organizerName: e.target.value })} />
              <div style={{ display: 'flex', gap: '8px' }}>
                <input className="es-input" placeholder="Email" required value={newOrg.email} onChange={(e) => setNewOrg({ ...newOrg, email: e.target.value })} />
                <input className="es-input" placeholder="Mobile" required value={newOrg.mobile} onChange={(e) => setNewOrg({ ...newOrg, mobile: e.target.value })} />
              </div>
              <input className="es-input" placeholder="Organization / Club Name" value={newOrg.organizationName} onChange={(e) => setNewOrg({ ...newOrg, organizationName: e.target.value })} />
              <div style={{ display: 'flex', gap: '8px' }}>
                <button type="submit" className="es-btn es-btn-primary es-btn-sm">{editingOrgId ? 'Update Organizer' : 'Add Organizer'}</button>
                {editingOrgId && <button type="button" className="es-btn es-btn-outline es-btn-sm" onClick={() => { setEditingOrgId(null); setNewOrg({ organizerName: '', email: '', mobile: '', organizationName: '' }); }}>Cancel</button>}
              </div>
            </form>
            <div style={{ maxHeight: '160px', overflowY: 'auto', display: 'grid', gap: '6px' }}>
              {organizers.map((o) => (
                <div key={o.organizerId} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', fontSize: '12px', padding: '6px 0', borderBottom: '1px solid #F1F5F9', gap: '6px' }}>
                  <span><b>{o.organizerName}</b> <small style={{ color: '#64748B' }}>{o.email}</small></span>
                  <div style={{ display: 'flex', gap: '4px' }}>
                    <button type="button" className="es-btn es-btn-outline es-btn-sm" onClick={() => { setEditingOrgId(o.organizerId); setNewOrg({ organizerName: o.organizerName || '', email: o.email || '', mobile: o.mobile || '', organizationName: o.organizationName || '' }); }}>Edit</button>
                    <button type="button" className="es-btn es-btn-danger es-btn-sm" onClick={() => { if (window.confirm(`Delete organizer ${o.organizerName}?`)) void act(() => adminApi.deleteOrganizer(o.organizerId), 'Organizer deleted.'); }}>
                      <Trash2 size={12} />
                    </button>
                  </div>
                </div>
              ))}
            </div>
          </section>
        </div>
      )}

      {tab === 'comms' && (
        <div style={{ display: 'grid', gap: '18px' }}>
          <section className="es-card">
            <h3 style={{ marginTop: 0, display: 'flex', alignItems: 'center', gap: '8px' }}><MessageCircle size={17} color="#0D99FF" /> WhatsApp Approved Template ({optedInUsers.length} opted-in)</h3>
            <form onSubmit={(e) => { e.preventDefault(); act(() => adminApi.sendWhatsAppTemplate(Number(waForm.userId), waForm.title, waForm.message), 'WhatsApp message queued.'); }} className="es-form-grid">
              <select className="es-select" required value={waForm.userId} onChange={(e) => setWaForm({ ...waForm, userId: e.target.value })}>
                <option value="">Select opted-in user</option>
                {optedInUsers.map((u) => <option key={u.userId} value={u.userId}>{u.name} ({u.mobile})</option>)}
              </select>
              <input className="es-input" placeholder="Event / Template Title" required value={waForm.title} onChange={(e) => setWaForm({ ...waForm, title: e.target.value })} />
              <input className="es-input span-2" placeholder="Approved message body" required value={waForm.message} onChange={(e) => setWaForm({ ...waForm, message: e.target.value })} />
              <button type="submit" className="es-btn es-btn-primary">Send WhatsApp Template</button>
            </form>
            {waMessages.length > 0 && (
              <div className="admin-table-wrap" style={{ marginTop: '14px' }}>
                <table className="admin-table">
                  <thead><tr><th>Direction</th><th>Contact</th><th>Status</th><th>Message / Details</th></tr></thead>
                  <tbody>
                    {waMessages.slice(0, 15).map((m, i) => (
                      <tr key={m.id || i}>
                        <td><span className="es-pill-blue">{m.direction || 'LOG'}</span></td>
                        <td>{m.phoneNumber || m.recipientPhone || m.senderPhone || '-'}</td>
                        <td><span className="es-pill-yellow">{m.status || m.deliveryStatus || '-'}</span></td>
                        <td>{m.messageBody || m.content || m.templateName || '-'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>

          <section className="es-card">
            <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '10px', marginBottom: '12px', alignItems: 'center' }}>
              <h3 style={{ margin: 0, display: 'flex', alignItems: 'center', gap: '8px' }}><Mail size={17} color="#0D99FF" /> Email Outbox ({filteredEmails.length})</h3>
              <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
                <select className="es-select" style={{ width: '150px' }} value={emailStatusFilter} onChange={(e) => setEmailStatusFilter(e.target.value)}>
                  <option value="ALL">All Statuses</option>
                  <option value="SENT">SENT</option>
                  <option value="PENDING">PENDING</option>
                  <option value="FAILED">FAILED</option>
                </select>
                <form
                  onSubmit={(e) => {
                    e.preventDefault();
                    if (testEmailRecipient.trim()) void act(() => adminApi.sendTestEmail(testEmailRecipient.trim()), `Test email queued to ${testEmailRecipient.trim()}.`);
                  }}
                  style={{ display: 'flex', gap: '6px' }}
                >
                  <input className="es-input" type="email" style={{ width: '210px' }} value={testEmailRecipient} onChange={(e) => setTestEmailRecipient(e.target.value)} placeholder="Test recipient email" required />
                  <button type="submit" className="es-btn es-btn-yellow es-btn-sm"><Send size={12} /> Send Test</button>
                </form>
              </div>
            </div>
            <div className="admin-table-wrap">
              <table className="admin-table">
                <thead><tr><th>Recipient</th><th>Subject</th><th>Status</th><th>Attempts</th><th>Action</th></tr></thead>
                <tbody>
                  {filteredEmails.slice(0, 30).map((em) => (
                    <tr key={em.id}>
                      <td>{em.recipient}</td>
                      <td>{em.subject}{em.lastError ? <small style={{ color: '#BE123C' }}>{em.lastError}</small> : null}</td>
                      <td><span className="es-pill-yellow">{em.status}</span></td>
                      <td>{em.attempts ?? 0}</td>
                      <td>{em.status !== 'SENT' && <button type="button" className="es-btn es-btn-outline es-btn-sm" onClick={() => act(() => adminApi.retryEmail(em.id), 'Retry queued.')}>Retry</button>}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </section>

          <section className="es-card">
            <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '10px', marginBottom: '12px', alignItems: 'center' }}>
              <h3 style={{ margin: 0 }}>Event Feedback ({filteredFeedbacks.length})</h3>
              <select className="es-select" style={{ width: '220px' }} value={feedbackEventFilter} onChange={(e) => setFeedbackEventFilter(e.target.value)}>
                <option value="ALL">All Events</option>
                {feedbackEvents.map((name) => <option key={name} value={name}>{name}</option>)}
              </select>
            </div>
            {filteredFeedbacks.length === 0 ? (
              <p style={{ fontSize: '12px', color: '#64748B' }}>No feedback submitted yet.</p>
            ) : (
              filteredFeedbacks.slice(0, 25).map((f, i) => (
                <div key={i} style={{ fontSize: '12px', padding: '8px 0', borderBottom: '1px solid #F1F5F9' }}>
                  <strong>{f.eventName}</strong> · ★ {f.rating}/5 {f.userName ? `(${f.userName})` : ''} — {f.comment || 'No comment'}
                </div>
              ))
            )}
          </section>
        </div>
      )}

      {rescheduleEvent && (
        <div className="es-modal-backdrop">
          <div className="es-modal" style={{ maxWidth: '520px' }}>
            <div className="es-modal-head">
              <div>
                <span className="es-pill-yellow">RESCHEDULE EVENT</span>
                <h2>{rescheduleEvent.eventName}</h2>
              </div>
              <button type="button" className="es-modal-close" onClick={() => setRescheduleEvent(null)}><X size={16} /></button>
            </div>
            <form
              className="es-modal-body"
              onSubmit={async (e) => {
                e.preventDefault();
                const ok = await act(
                  () =>
                    adminApi.updateEvent(rescheduleEvent.eventId, {
                      eventName: rescheduleEvent.eventName,
                      description: rescheduleEvent.description || '',
                      venue: rescheduleForm.venue.trim(),
                      capacity: rescheduleEvent.capacity || 100,
                      eventType: (rescheduleEvent.eventType || 'FREE').toUpperCase(),
                      registrationFee: Number(rescheduleEvent.registrationFee || 0),
                      upiId: rescheduleEvent.upiId || null,
                      categoryId: rescheduleEvent.categoryId,
                      organizerId: rescheduleEvent.organizerId,
                      eventDate: rescheduleForm.eventDate,
                      startTime: `${rescheduleForm.startTime}:00`,
                      endTime: `${rescheduleForm.endTime}:00`,
                      registrationStart: `${rescheduleForm.registrationStart}:00`,
                      registrationEnd: `${rescheduleForm.registrationEnd}:00`,
                      allowGroupRegistration: Boolean(rescheduleEvent.allowGroupRegistration),
                      maxGroupSize: rescheduleEvent.maxGroupSize || 5,
                      eventImage: rescheduleEvent.eventImage || null,
                      organizerPhone: rescheduleEvent.organizerPhone || null,
                    }),
                  'Event rescheduled and registered participants notified.'
                );
                if (ok) setRescheduleEvent(null);
              }}
            >
              <div className="es-form-grid">
                <label className="es-field span-2">Venue<input className="es-input" required value={rescheduleForm.venue} onChange={(e) => setRescheduleForm({ ...rescheduleForm, venue: e.target.value })} /></label>
                <label className="es-field">New Date<input type="date" className="es-input" required value={rescheduleForm.eventDate} onChange={(e) => setRescheduleForm({ ...rescheduleForm, eventDate: e.target.value })} /></label>
                <label className="es-field">Start Time<input type="time" className="es-input" required value={rescheduleForm.startTime} onChange={(e) => setRescheduleForm({ ...rescheduleForm, startTime: e.target.value })} /></label>
                <label className="es-field">End Time<input type="time" className="es-input" required value={rescheduleForm.endTime} onChange={(e) => setRescheduleForm({ ...rescheduleForm, endTime: e.target.value })} /></label>
                <label className="es-field">Registration Opens<input type="datetime-local" className="es-input" required value={rescheduleForm.registrationStart} onChange={(e) => setRescheduleForm({ ...rescheduleForm, registrationStart: e.target.value })} /></label>
                <label className="es-field">Registration Closes<input type="datetime-local" className="es-input" required value={rescheduleForm.registrationEnd} onChange={(e) => setRescheduleForm({ ...rescheduleForm, registrationEnd: e.target.value })} /></label>
              </div>
              <div style={{ marginTop: '14px', display: 'flex', gap: '8px', justifyContent: 'flex-end' }}>
                <button type="button" className="es-btn es-btn-outline" onClick={() => setRescheduleEvent(null)}>Cancel</button>
                <button type="submit" className="es-btn es-btn-primary">Save New Schedule</button>
              </div>
            </form>
          </div>
        </div>
      )}

      {hubEvent && (
        <div className="es-modal-backdrop">
          <div className="es-modal" style={{ maxWidth: '860px' }}>
            <div className="es-modal-head">
              <div>
                <span className="es-pill-yellow">ADMIN EVENT HUB &amp; COMPETITION MANAGER</span>
                <h2>{hubEvent.eventName}</h2>
              </div>
              <button type="button" className="es-modal-close" onClick={() => setHubEvent(null)}><X size={16} /></button>
            </div>
            <div className="es-modal-body">
              <EventHubPanel event={hubEvent} user={user} isAdminMode />
            </div>
          </div>
        </div>
      )}
    </main>
  );
}
