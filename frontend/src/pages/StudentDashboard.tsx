import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react';
import {
  ArrowUpRight,
  Bookmark,
  CalendarDays,
  CalendarPlus,
  CreditCard,
  Download,
  Mail,
  MapPin,
  Phone,
  PlusCircle,
  QrCode,
  RefreshCw,
  Search,
  Share2,
  Star,
  Ticket,
  Trash2,
  UsersRound,
  X,
} from 'lucide-react';
import {
  aiApi,
  eventsApi,
  feedbackApi,
  paymentsApi,
  profileApi,
  proposalsApi,
  registrationsApi,
  type EventItem,
  type PaymentItem,
  type RegistrationItem,
  type UpiQrData,
} from '../api/eventSphereApi';
import ProgressiveImage from '../components/ProgressiveImage';
import SkeletonLoader from '../components/SkeletonLoader';
import { defaultRegEnd, defaultRegStart, downloadCalendarInvite, getRegistrationStatusInfo } from '../utils/eventUtils';

type User = { name?: string; email?: string; role?: string; adminScope?: string; collegeName?: string; department?: string };

export default function StudentDashboard({
  user,
  discoveryOnly = false,
  initialEventId = null,
  onClearInitialEvent,
}: {
  user: User;
  discoveryOnly?: boolean;
  initialEventId?: number | null;
  onClearInitialEvent?: () => void;
}) {
  const isAdminUser = user.role?.toUpperCase() === 'ADMIN' || Boolean(user.adminScope && user.adminScope !== 'NONE');
  const savedStorageKey = `eventsphere_saved_${user.email || 'guest'}`;

  const [tab, setTab] = useState<'explore' | 'passes' | 'payments' | 'proposals'>('explore');
  const [events, setEvents] = useState<EventItem[]>([]);
  const [categories, setCategories] = useState<any[]>([]);
  const [colleges, setColleges] = useState<any[]>([]);
  const [recommended, setRecommended] = useState<EventItem[]>([]);
  const [selectedCategory, setSelectedCategory] = useState<string>('ALL');
  const [eventTypeFilter, setEventTypeFilter] = useState<'ALL' | 'FREE' | 'PAID'>('ALL');
  const [regStatusFilter, setRegStatusFilter] = useState<'ALL' | 'ONGOING' | 'UPCOMING' | 'CLOSED'>('ALL');
  const [sortBy, setSortBy] = useState<'DATE' | 'RATING' | 'POPULAR' | 'FEE'>('DATE');
  const [showFilters, setShowFilters] = useState(false);
  const [savedOnly, setSavedOnly] = useState(false);
  const [savedIds, setSavedIds] = useState<number[]>(() => {
    try {
      const raw = localStorage.getItem(savedStorageKey);
      return raw ? (JSON.parse(raw) as number[]) : [];
    } catch {
      return [];
    }
  });
  const [registrations, setRegistrations] = useState<RegistrationItem[]>([]);
  const [payments, setPayments] = useState<PaymentItem[]>([]);
  const [proposals, setProposals] = useState<EventItem[]>([]);
  const [partialError, setPartialError] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [query, setQuery] = useState('');
  const [page, setPage] = useState(0);
  const [eventTotal, setEventTotal] = useState(0);
  const [hasMore, setHasMore] = useState(false);
  const [loadingMore, setLoadingMore] = useState(false);
  const loadMoreLock = useRef(false);
  const loadMoreMarker = useRef<HTMLDivElement | null>(null);
  const propBannerRef = useRef<HTMLInputElement | null>(null);

  // Registration & Event Detail Modal
  const [activeEvent, setActiveEvent] = useState<EventItem | null>(null);
  const [reconcileBusyId, setReconcileBusyId] = useState<number | null>(null);
  const [razorpayPollingId, setRazorpayPollingId] = useState<number | null>(null);
  const [availability, setAvailability] = useState<{ capacity: number; occupiedSeats: number; availableSeats: number } | null>(null);
  const [eventReviews, setEventReviews] = useState<any[]>([]);
  const [isGroup, setIsGroup] = useState(false);
  const [teamName, setTeamName] = useState('');
  const [teamSize, setTeamSize] = useState(2);
  const [teamMembers, setTeamMembers] = useState('');
  const [regBusy, setRegBusy] = useState(false);
  const [pendingReg, setPendingReg] = useState<RegistrationItem | null>(null);
  const [upiQr, setUpiQr] = useState<UpiQrData | null>(null);

  // Ticket Pass Modal & Feedback Modal
  const [ticketModal, setTicketModal] = useState<RegistrationItem | null>(null);
  const [ticketQrUrl, setTicketQrUrl] = useState('');
  const [ticketQrLoading, setTicketQrLoading] = useState(false);
  const [emailBusyId, setEmailBusyId] = useState<number | null>(null);
  const [feedbackReg, setFeedbackReg] = useState<RegistrationItem | null>(null);
  const [fbForm, setFbForm] = useState({ rating: 5, organizationRating: 5, speakerRating: 5, facilitiesRating: 5, comment: '' });

  // Proposal form
  const [propForm, setPropForm] = useState(() => ({
    eventName: '',
    description: '',
    venue: '',
    capacity: 100,
    eventType: 'FREE',
    registrationFee: 0,
    upiId: '',
    categoryId: '',
    collegeId: '',
    department: user.department || '',
    eventDate: '',
    startTime: '10:00',
    endTime: '13:00',
    registrationStart: defaultRegStart(),
    registrationEnd: defaultRegEnd(),
    allowGroupRegistration: false,
    maxGroupSize: 5,
    eventImage: '',
    organizerPhone: '',
  }));

  const loadPersonalData = useCallback(async () => {
    if (discoveryOnly || isAdminUser) return;
    const [regRes, payRes, propRes] = await Promise.allSettled([
      registrationsApi.getMine(),
      paymentsApi.getMine(),
      proposalsApi.getMine(),
    ]);
    const failures: string[] = [];
    if (regRes.status === 'fulfilled') setRegistrations(Array.isArray(regRes.value.data) ? regRes.value.data : []);
    else failures.push('registrations');
    if (payRes.status === 'fulfilled') setPayments(Array.isArray(payRes.value.data) ? payRes.value.data : []);
    else failures.push('payments');
    if (propRes.status === 'fulfilled') setProposals(Array.isArray(propRes.value.data) ? propRes.value.data : []);
    else failures.push('proposals');
    setPartialError(failures.length ? `Could not refresh ${failures.join(', ')}.` : '');
  }, [discoveryOnly, isAdminUser]);

  useEffect(() => {
    eventsApi.getCategories().then(({ data }) => setCategories(Array.isArray(data) ? data : [])).catch(() => {});
    eventsApi.getColleges().then(({ data }) => {
      const list = Array.isArray(data) ? data : [];
      setColleges(list);
      if (user.collegeName) {
        const matched = list.find((c: any) => (c.collegeName || '').trim().toLowerCase() === user.collegeName?.trim().toLowerCase());
        if (matched?.collegeId) {
          setPropForm((prev) => ({
            ...prev,
            collegeId: prev.collegeId || String(matched.collegeId),
            department: prev.department || user.department || '',
          }));
        }
      }
    }).catch(() => {});
    eventsApi.getRecommended().then(({ data }) => setRecommended(Array.isArray(data) ? data : [])).catch(() => {});
    const timer = window.setTimeout(() => { void loadPersonalData(); }, 0);
    return () => window.clearTimeout(timer);
  }, [loadPersonalData, user.collegeName, user.department]);

  useEffect(() => {
    let live = true;
    const controller = new AbortController();
    const timer = window.setTimeout(() => {
      const req = query.trim()
        ? eventsApi.search(query.trim(), 0, 9)
        : eventsApi.getPage(0, 9);
      req
        .then(({ data }) => {
          if (!live) return;
          setEvents(Array.isArray(data.content) ? data.content : []);
          setEventTotal(data.totalElements || 0);
          setHasMore(!data.last);
          setPage(0);
        })
        .catch((requestError: any) => {
          if (live && requestError.code !== 'ERR_CANCELED') {
            setError(requestError.response?.data?.message || 'Could not load events.');
          }
        })
        .finally(() => {
          if (live) setLoading(false);
        });
    }, query.trim() ? 250 : 0);
    return () => {
      live = false;
      controller.abort();
      window.clearTimeout(timer);
    };
  }, [query]);

  const openEventModal = useCallback(async (ev: EventItem) => {
    setActiveEvent(ev);
    setPendingReg(null);
    setUpiQr(null);
    setAvailability(null);
    setEventReviews([]);
    setIsGroup(false);
    setTeamName('');
    setTeamSize(2);
    setTeamMembers('');
    setError('');
    try {
      const requests: Array<Promise<any>> = [feedbackApi.getForEvent(ev.eventId)];
      if (!isAdminUser) {
        requests.unshift(registrationsApi.getAvailability(ev.eventId));
      }
      const results = await Promise.allSettled(requests);
      if (!isAdminUser) {
        if (results[0]?.status === 'fulfilled') setAvailability(results[0].value.data);
        if (results[1]?.status === 'fulfilled') setEventReviews(Array.isArray(results[1].value.data) ? results[1].value.data : []);
      } else if (results[0]?.status === 'fulfilled') {
        setEventReviews(Array.isArray(results[0].value.data) ? results[0].value.data : []);
      }
    } catch {
      // Optional modal details
    }
  }, [isAdminUser]);

  useEffect(() => {
    if (!initialEventId) return;
    eventsApi.getById(initialEventId)
      .then(({ data }) => {
        if (data) void openEventModal(data);
      })
      .catch(() => setError(`Event #${initialEventId} is not currently published.`))
      .finally(() => onClearInitialEvent?.());
  }, [initialEventId, onClearInitialEvent, openEventModal]);

  const loadNextPage = useCallback(() => {
    if (loadMoreLock.current || !hasMore || loading || loadingMore) return;
    loadMoreLock.current = true;
    setLoadingMore(true);
    const req = query.trim() ? eventsApi.search(query.trim(), page + 1, 9) : eventsApi.getPage(page + 1, 9);
    req
      .then(({ data }) => {
        setEvents((current) => [...current, ...(data.content || [])]);
        setHasMore(!data.last);
        setEventTotal(data.totalElements || 0);
        setPage((current) => current + 1);
      })
      .catch(() => setError('More events could not be loaded.'))
      .finally(() => {
        loadMoreLock.current = false;
        setLoadingMore(false);
      });
  }, [hasMore, loading, loadingMore, page, query]);

  useEffect(() => {
    const marker = loadMoreMarker.current;
    if (!marker || !hasMore || loading || loadingMore) return;
    if (!('IntersectionObserver' in window)) return;
    const observer = new IntersectionObserver(([entry]) => {
      if (entry.isIntersecting) loadNextPage();
    }, { rootMargin: '300px 0px' });
    observer.observe(marker);
    return () => observer.disconnect();
  }, [hasMore, loading, loadingMore, loadNextPage]);

  const toggleSaveEvent = (eventId: number, e?: React.MouseEvent) => {
    e?.stopPropagation();
    setSavedIds((prev) => {
      const next = prev.includes(eventId) ? prev.filter((id) => id !== eventId) : [...prev, eventId];
      try {
        localStorage.setItem(savedStorageKey, JSON.stringify(next));
      } catch {
        // Ignore storage quota errors
      }
      return next;
    });
  };

  const shareEventLink = async (ev: EventItem, e?: React.MouseEvent) => {
    e?.stopPropagation();
    const shareUrl = `${window.location.origin}${window.location.pathname}?event=${ev.eventId}`;
    try {
      if (navigator.share) {
        await navigator.share({ title: ev.eventName, text: `Check out ${ev.eventName} on EventSphere`, url: shareUrl });
      } else {
        await navigator.clipboard?.writeText(shareUrl);
        setNotice(`Event link copied for "${ev.eventName}"!`);
      }
    } catch {
      try {
        await navigator.clipboard?.writeText(shareUrl);
        setNotice(`Event link copied for "${ev.eventName}"!`);
      } catch {
        setNotice(`Share URL: ${shareUrl}`);
      }
    }
  };

  const openTicketPass = async (reg: RegistrationItem) => {
    setTicketModal(reg);
    setTicketQrUrl('');
    setTicketQrLoading(true);
    try {
      const { data } = await registrationsApi.getTicketQr(reg.registrationId);
      setTicketQrUrl(data.qrCodeDataUrl || '');
    } catch {
      setTicketQrUrl('');
    } finally {
      setTicketQrLoading(false);
    }
  };

  const handleRegister = async (e: FormEvent) => {
    e.preventDefault();
    if (!activeEvent) return;
    if (isAdminUser) {
      setError('Administrator accounts cannot register for events.');
      return;
    }
    setRegBusy(true);
    setError('');
    try {
      const { data } = await registrationsApi.register({
        eventId: activeEvent.eventId,
        isGroupRegistration: isGroup,
        teamName: isGroup ? teamName.trim() : undefined,
        teamSize: isGroup ? teamSize : 1,
        teamMembers: isGroup ? teamMembers.trim() : undefined,
      });
      await loadPersonalData();
      if (data.registrationStatus === 'PAYMENT_PENDING') {
        setPendingReg(data);
        setNotice('Seat reserved for 15 minutes. Complete payment below to confirm.');
      } else {
        setNotice(`Confirmed! Ticket code: ${data.ticketCode || `ES-${data.registrationId}`}`);
        setActiveEvent(null);
      }
    } catch (err: any) {
      setError(err.response?.data?.message || 'Registration failed.');
    } finally {
      setRegBusy(false);
    }
  };

  const handleShowUpiQr = async (registrationId: number) => {
    setError('');
    try {
      const { data } = await paymentsApi.getUpiQr(registrationId);
      setUpiQr(data);
    } catch (err: any) {
      setError(err.response?.data?.message || 'UPI QR is unavailable for this registration.');
    }
  };

  const loadRazorpayCheckout = (): Promise<any> => {
    const existing = (window as any).Razorpay;
    if (existing) return Promise.resolve(existing);
    return new Promise((resolve, reject) => {
      const script = document.createElement('script');
      script.src = 'https://checkout.razorpay.com/v1/checkout.js';
      script.async = true;
      script.onload = () => {
        if ((window as any).Razorpay) resolve((window as any).Razorpay);
        else reject(new Error('Razorpay SDK unavailable after load.'));
      };
      script.onerror = () => reject(new Error('Could not load Razorpay checkout script.'));
      document.body.appendChild(script);
    });
  };

  const handleReconcilePayment = async (registrationId: number) => {
    setError('');
    setReconcileBusyId(registrationId);
    try {
      const { data } = await paymentsApi.reconcile(registrationId);
      if (data?.paymentStatus === 'SUCCESS') {
        setNotice('Payment confirmed and registration synced!');
        setActiveEvent(null);
        setPendingReg(null);
      } else {
        setNotice(`Latest payment status: ${data?.paymentStatus || 'PENDING'}. Complete Razorpay or UPI checkout to confirm.`);
      }
      await loadPersonalData();
    } catch (err: any) {
      setError(err.response?.data?.message || 'Could not reconcile payment status yet.');
    } finally {
      setReconcileBusyId(null);
    }
  };

  const handleRazorpayPay = async (registrationId: number) => {
    setError('');
    try {
      const [{ data: order }, Rzp] = await Promise.all([
        paymentsApi.initiate(registrationId),
        loadRazorpayCheckout(),
      ]);
      setRazorpayPollingId(registrationId);
      const rzp = new Rzp({
        key: order.razorpayKeyId,
        amount: order.amount,
        currency: order.currency || 'INR',
        name: 'EventSphere',
        description: order.eventName,
        order_id: order.razorpayOrderId,
        prefill: { name: order.participantName, email: order.participantEmail, contact: order.participantMobile },
        config: {
          display: {
            blocks: {
              upi: { name: 'Pay via UPI', instruments: [{ method: 'upi' }] },
            },
            sequence: ['block.upi'],
            preferences: { show_default_blocks: false },
          },
        },
        modal: {
          ondismiss: () => {
            setNotice('Checkout closed. If you completed payment, click Verify Payment.');
          },
        },
        handler: async (resp: any) => {
          try {
            await paymentsApi.verify({
              razorpayOrderId: resp.razorpay_order_id,
              razorpayPaymentId: resp.razorpay_payment_id,
              razorpaySignature: resp.razorpay_signature,
            });
            setNotice('Payment verified and registration confirmed!');
            setRazorpayPollingId(null);
            setActiveEvent(null);
            setPendingReg(null);
            loadPersonalData();
          } catch (err: any) {
            setError(err.response?.data?.message || 'Payment verification failed.');
          }
        },
      });
      rzp.on?.('payment.failed', (resp: any) => {
        setRazorpayPollingId(null);
        setError(resp?.error?.description || 'Razorpay payment failed. Please retry or use UPI QR.');
      });
      rzp.open();
    } catch (err: any) {
      setRazorpayPollingId(null);
      setError(err?.response?.data?.message || err?.message || 'Could not initiate payment. You can still use the Event UPI QR code.');
    }
  };

  useEffect(() => {
    if (!razorpayPollingId) return;
    let attempts = 0;
    const interval = window.setInterval(async () => {
      attempts += 1;
      if (attempts > 30) {
        setRazorpayPollingId(null);
        return;
      }
      try {
        const { data } = await paymentsApi.reconcile(razorpayPollingId);
        if (data?.paymentStatus === 'SUCCESS') {
          setRazorpayPollingId(null);
          setNotice('Payment captured and registration confirmed automatically!');
          setActiveEvent(null);
          setPendingReg(null);
          await loadPersonalData();
        }
      } catch {
        // Payment not captured yet; keep polling
      }
    }, 4000);
    return () => window.clearInterval(interval);
  }, [razorpayPollingId, loadPersonalData]);

  const handleCancelReg = async (regId: number) => {
    if (!window.confirm('Cancel this registration?')) return;
    try {
      await registrationsApi.cancel(regId);
      setNotice('Registration cancelled.');
      loadPersonalData();
    } catch (err: any) {
      setError(err.response?.data?.message || 'Could not cancel registration.');
    }
  };

  const handleEmailReceipt = async (regId: number) => {
    setEmailBusyId(regId);
    try {
      const { data } = await registrationsApi.emailReceipt(regId);
      setNotice(data.message || 'Official receipt emailed!');
    } catch (err: any) {
      setError(err.response?.data?.message || 'Could not email receipt.');
    } finally {
      setEmailBusyId(null);
    }
  };

  const handleRequestRefund = async (paymentId: number) => {
    const reason = window.prompt('Reason for refund request:');
    if (!reason || !reason.trim()) return;
    try {
      await paymentsApi.requestRefund(paymentId, reason.trim());
      setNotice('Refund request submitted.');
      loadPersonalData();
    } catch (err: any) {
      setError(err.response?.data?.message || 'Could not submit refund request.');
    }
  };

  const handleSubmitFeedback = async (e: FormEvent) => {
    e.preventDefault();
    if (!feedbackReg?.eventId) return;
    try {
      await feedbackApi.submit({ eventId: feedbackReg.eventId, ...fbForm });
      setNotice('Thank you for your feedback!');
      setFeedbackReg(null);
    } catch (err: any) {
      setError(err.response?.data?.message || 'Could not submit feedback.');
    }
  };

  const handleSubmitProposal = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      const payload = {
        eventName: propForm.eventName.trim(),
        description: propForm.description.trim(),
        venue: propForm.venue.trim(),
        capacity: Number(propForm.capacity),
        eventType: propForm.eventType,
        registrationFee: propForm.eventType === 'PAID' ? Number(propForm.registrationFee) : 0,
        upiId: propForm.eventType === 'PAID' ? propForm.upiId.trim() : null,
        categoryId: Number(propForm.categoryId),
        eventDate: propForm.eventDate,
        startTime: `${propForm.startTime}:00`,
        endTime: `${propForm.endTime}:00`,
        registrationStart: propForm.registrationStart ? `${propForm.registrationStart}:00` : `${defaultRegStart()}:00`,
        registrationEnd: propForm.registrationEnd ? `${propForm.registrationEnd}:00` : `${defaultRegEnd(propForm.eventDate)}:00`,
        allowGroupRegistration: propForm.allowGroupRegistration,
        maxGroupSize: propForm.allowGroupRegistration ? Number(propForm.maxGroupSize) : 5,
        eventImage: propForm.eventImage || null,
        organizerPhone: propForm.organizerPhone || null,
      };
      await proposalsApi.submit(payload, Number(propForm.collegeId || 0), (user.department || propForm.department).trim());
      setNotice('Event proposal submitted to your college & department admin for review!');
      setPropForm((prev) => ({ ...prev, eventName: '', description: '', venue: '', eventImage: '' }));
      if (propBannerRef.current) propBannerRef.current.value = '';
      loadPersonalData();
    } catch (err: any) {
      setError(err.response?.data?.message || 'Could not submit proposal.');
    }
  };

  const filtered = events
    .filter((ev) => {
      const matchesQuery = `${ev.eventName} ${ev.description ?? ''} ${ev.categoryName ?? ''} ${ev.venue ?? ''}`.toLowerCase().includes(query.toLowerCase());
      const matchesCat = selectedCategory === 'ALL' || ev.categoryName === selectedCategory;
      const matchesType = eventTypeFilter === 'ALL' || (ev.eventType || 'FREE').toUpperCase() === eventTypeFilter;
      const matchesSaved = !savedOnly || savedIds.includes(ev.eventId);
      const regInfo = getRegistrationStatusInfo(ev);
      const matchesRegStatus = regStatusFilter === 'ALL' || regInfo.state === regStatusFilter;
      return matchesQuery && matchesCat && matchesType && matchesSaved && matchesRegStatus;
    })
    .slice()
    .sort((a, b) => {
      if (sortBy === 'RATING') return (b.averageRating || 0) - (a.averageRating || 0);
      if (sortBy === 'POPULAR') return (b.registeredSeats || 0) - (a.registeredSeats || 0);
      if (sortBy === 'FEE') return (a.registrationFee || 0) - (b.registrationFee || 0);
      return (a.eventDate || '9999-12-31').localeCompare(b.eventDate || '9999-12-31');
    });

  if (loading) return <main className="app-page"><SkeletonLoader /></main>;

  return (
    <main className="app-page">
      {!discoveryOnly && (
        <header className="dashboard-welcome">
          <div>
            <span className="app-eyebrow">STUDENT ACTIVITY HUB</span>
            <h1>Good to see you, {user.name?.split(' ')[0] || 'there'}.</h1>
            <p>{user.collegeName ? `${user.collegeName}${user.department ? ` · ${user.department}` : ''}` : 'Your next great campus story starts here.'}</p>
          </div>
          <div className="welcome-ticket">
            <Ticket size={21} />
            <span>
              Active Passes<br />
              <b>{registrations.filter((r) => r.registrationStatus === 'REGISTERED').length}</b>
            </span>
          </div>
        </header>
      )}

      {!discoveryOnly && !isAdminUser && (
        <div className="es-tabs">
          <button type="button" className={`es-tab ${tab === 'explore' ? 'active' : ''}`} onClick={() => setTab('explore')}>
            Explore Events <span className="es-tab-badge">{eventTotal}</span>
          </button>
          <button type="button" className={`es-tab ${tab === 'passes' ? 'active' : ''}`} onClick={() => setTab('passes')}>
            My Passes <span className="es-tab-badge">{registrations.length}</span>
          </button>
          <button type="button" className={`es-tab ${tab === 'payments' ? 'active' : ''}`} onClick={() => setTab('payments')}>
            Payments & Refunds <span className="es-tab-badge">{payments.length}</span>
          </button>
          <button type="button" className={`es-tab ${tab === 'proposals' ? 'active' : ''}`} onClick={() => setTab('proposals')}>
            Propose Event <span className="es-tab-badge">{proposals.length}</span>
          </button>
        </div>
      )}

      {partialError && (
        <div className="es-notice es-notice-warn">
          <span>{partialError}</span>
          <button type="button" className="es-btn es-btn-outline es-btn-sm" onClick={() => void loadPersonalData()}>
            <RefreshCw size={12} /> Retry
          </button>
        </div>
      )}
      {notice && (
        <div className="es-notice es-notice-success">
          <span>{notice}</span>
          <button type="button" style={{ background: 'none', border: 0 }} onClick={() => setNotice('')} aria-label="Dismiss"><X size={14} /></button>
        </div>
      )}
      {error && <div className="es-notice es-notice-error" role="alert">{error}</div>}

      {(discoveryOnly || tab === 'explore') && (
        <>
          {!discoveryOnly && (
            <section className="dashboard-stats">
              <div className="stat-card"><span>Events to explore</span><strong>{eventTotal}</strong><CalendarDays /></div>
              <div className="stat-card"><span>Your registrations</span><strong>{registrations.length}</strong><Ticket /></div>
              <div className="stat-card"><span>Proposals submitted</span><strong>{proposals.length}</strong><UsersRound /></div>
            </section>
          )}

          {!discoveryOnly && !query.trim() && recommended.length > 0 && (
            <section style={{ marginBottom: '24px' }}>
              <div className="section-heading" style={{ marginBottom: '12px' }}>
                <div>
                  <span className="app-eyebrow">SMART DISCOVERY</span>
                  <h2 style={{ fontSize: '20px', margin: '4px 0 0' }}>Recommended For You</h2>
                </div>
              </div>
              <div className="event-grid">
                {recommended.slice(0, 3).map((ev) => (
                  <article className="event-card" key={`rec-${ev.eventId}`} onClick={() => void openEventModal(ev)} style={{ cursor: 'pointer' }}>
                    <div className="event-cover">
                      {ev.eventImage && <ProgressiveImage className="event-cover-image" src={ev.eventImage} alt={ev.eventName} eager />}
                      <span>{ev.categoryName || 'RECOMMENDED'}</span>
                      <b>{ev.registrationFee && ev.registrationFee > 0 ? `₹${ev.registrationFee}` : 'Free'}</b>
                    </div>
                    <div className="event-card-body">
                      <div className="event-title-row">
                        <h3>{ev.eventName}</h3>
                        <ArrowUpRight size={17} />
                      </div>
                      <p className="event-description">{ev.description || 'Tailored campus pick based on your profile and interests.'}</p>
                      <div className="event-meta">
                        <span><CalendarDays size={14} />{ev.eventDate || 'Date TBA'}</span>
                        <span><MapPin size={14} />{ev.venue || 'Campus'}</span>
                      </div>
                    </div>
                  </article>
                ))}
              </div>
            </section>
          )}

          <section className="section-heading event-section-title">
            <div>
              <span className="app-eyebrow">HANDPICKED FOR YOU</span>
              <h2>{discoveryOnly ? 'Explore campus events' : 'Upcoming events'}</h2>
            </div>
            <label className="event-search">
              <Search size={16} />
              <input
                aria-label="Search events"
                placeholder="Search events"
                value={query}
                onChange={(e) => {
                  setQuery(e.target.value);
                  setError('');
                  setPage(0);
                  setHasMore(false);
                }}
              />
            </label>
          </section>

          <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', alignItems: 'center', marginBottom: showFilters ? '10px' : '18px' }}>
            <button
              type="button"
              className={`es-btn es-btn-sm ${showFilters || selectedCategory !== 'ALL' || eventTypeFilter !== 'ALL' || regStatusFilter !== 'ALL' ? 'es-btn-primary' : 'es-btn-outline'}`}
              onClick={() => setShowFilters((v) => !v)}
            >
              Filters {selectedCategory !== 'ALL' || eventTypeFilter !== 'ALL' || regStatusFilter !== 'ALL' ? '• Active' : '(Category, Price, Status, Sort)'}
            </button>
            <button
              type="button"
              className={`es-btn es-btn-sm ${savedOnly ? 'es-btn-yellow' : 'es-btn-outline'}`}
              onClick={() => setSavedOnly((v) => !v)}
            >
              <Bookmark size={12} fill={savedOnly ? '#854D0E' : 'none'} /> Saved ({savedIds.length})
            </button>
          </div>
          {showFilters && (
            <div className="es-card" style={{ marginBottom: '18px', padding: '14px', display: 'grid', gap: '10px' }}>
              <div className="es-chip-row">
                <button type="button" className={`es-btn es-btn-sm ${selectedCategory === 'ALL' ? 'es-btn-primary' : 'es-btn-outline'}`} onClick={() => setSelectedCategory('ALL')}>
                  All Categories
                </button>
                {categories.map((cat) => (
                  <button
                    key={cat.categoryId}
                    type="button"
                    className={`es-btn es-btn-sm ${selectedCategory === cat.categoryName ? 'es-btn-primary' : 'es-btn-outline'}`}
                    onClick={() => setSelectedCategory(cat.categoryName)}
                  >
                    {cat.categoryName}
                  </button>
                ))}
              </div>
              <div className="es-chip-row">
                {(['ALL', 'FREE', 'PAID'] as const).map((t) => (
                  <button
                    key={t}
                    type="button"
                    className={`es-btn es-btn-sm ${eventTypeFilter === t ? 'es-btn-yellow' : 'es-btn-outline'}`}
                    onClick={() => setEventTypeFilter(t)}
                  >
                    {t === 'ALL' ? 'All Prices' : t}
                  </button>
                ))}
                {([
                  ['ALL', 'All Status'],
                  ['ONGOING', 'Reg Ongoing'],
                  ['UPCOMING', 'Reg Upcoming'],
                  ['CLOSED', 'Reg Closed'],
                ] as const).map(([code, label]) => (
                  <button
                    key={code}
                    type="button"
                    className={`es-btn es-btn-sm ${regStatusFilter === code ? 'es-btn-primary' : 'es-btn-outline'}`}
                    onClick={() => setRegStatusFilter(code)}
                  >
                    {label}
                  </button>
                ))}
                <select
                  aria-label="Sort events"
                  className="es-input"
                  style={{ width: 'auto', minWidth: '150px', padding: '6px 10px', fontSize: '12px' }}
                  value={sortBy}
                  onChange={(e) => setSortBy(e.target.value as 'DATE' | 'RATING' | 'POPULAR' | 'FEE')}
                >
                  <option value="DATE">Sort: Soonest Date</option>
                  <option value="RATING">Sort: Top Rated</option>
                  <option value="POPULAR">Sort: Most Popular</option>
                  <option value="FEE">Sort: Lowest Fee</option>
                </select>
              </div>
            </div>
          )}

          {filtered.length ? (
            <>
              <div className="event-grid">
                {filtered.map((event, idx) => {
                  const isSaved = savedIds.includes(event.eventId);
                  const regInfo = getRegistrationStatusInfo(event);
                  return (
                    <article className="event-card" key={event.eventId} onClick={() => openEventModal(event)} style={{ cursor: 'pointer' }}>
                      <div className="event-cover">
                        {event.eventImage && <ProgressiveImage className="event-cover-image" src={event.eventImage} alt={event.eventName} eager={idx < 3} />}
                        <span>{event.categoryName || 'CAMPUS EVENT'}</span>
                        <div style={{ display: 'flex', gap: '6px', alignItems: 'center', zIndex: 1 }}>
                          <button
                            type="button"
                            onClick={(e) => toggleSaveEvent(event.eventId, e)}
                            title={isSaved ? 'Remove bookmark' : 'Save event'}
                            style={{ background: '#FFFFFFe8', border: '1px solid #ffffff88', borderRadius: '999px', width: '26px', height: '26px', display: 'grid', placeItems: 'center', color: '#086BAF' }}
                          >
                            <Bookmark size={12} fill={isSaved ? '#FFD438' : 'none'} />
                          </button>
                          <b>{event.eventDate ? new Date(`${event.eventDate}T00:00:00`).toLocaleDateString(undefined, { month: 'short', day: 'numeric' }) : 'SOON'}</b>
                        </div>
                      </div>
                      <div className="event-card-body">
                        <div className="event-title-row">
                          <h3>{event.eventName}</h3>
                          <ArrowUpRight size={17} />
                        </div>
                        <div style={{ margin: '6px 0 4px', display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
                          <span className={regInfo.state === 'ONGOING' ? 'es-pill-blue' : 'es-pill-yellow'}>
                            {regInfo.state === 'UPCOMING' ? `${regInfo.label} · ${regInfo.detail}` : regInfo.label}
                          </span>
                        </div>
                        <p className="event-description">{event.description || 'Connect, learn and be part of something happening on campus.'}</p>
                        <div className="event-meta">
                          <span><CalendarDays size={14} />{event.eventDate || 'Date TBA'}{event.startTime ? ` · ${event.startTime.slice(0, 5)}` : ''}</span>
                          <span><MapPin size={14} />{event.venue || 'Venue to be announced'}</span>
                        </div>
                        <div className="event-card-bottom">
                          <span>
                            {event.organizerName || 'EventSphere'}
                            {event.totalReviews && event.totalReviews > 0 ? ` · ★ ${event.averageRating}` : ''}
                          </span>
                          <strong>{event.registrationFee && event.registrationFee > 0 ? `₹${event.registrationFee}` : 'Free'}</strong>
                        </div>
                      </div>
                    </article>
                  );
                })}
              </div>
              <div className="event-load-marker" ref={loadMoreMarker} aria-hidden="true" />
              {loadingMore && <div className="event-loading-more" role="status">Loading more events…</div>}
              {!loadingMore && hasMore && (
                <button type="button" className="event-load-button" onClick={loadNextPage}>Load more events</button>
              )}
            </>
          ) : (
            <div className="empty-state">
              <h3>No events match this filter</h3>
              <p>Try another name, category, price filter, or clear saved filter.</p>
            </div>
          )}
        </>
      )}

      {!discoveryOnly && tab === 'passes' && (
        <div className="registration-list">
          {registrations.length === 0 ? (
            <div className="empty-state">
              <span className="empty-icon"><Ticket size={18} /></span>
              <h3>No registrations yet</h3>
              <p>Explore events and register to see your QR passes here.</p>
            </div>
          ) : (
            registrations.map((reg) => (
              <article className="registration-card" key={reg.registrationId} style={{ flexWrap: 'wrap' }}>
                <div className="registration-icon"><Ticket size={18} /></div>
                <div>
                  <h3>{reg.eventName}</h3>
                  <p>
                    {reg.eventDate || 'TBA'} · {reg.venue || 'Campus'} · Code: <b>{reg.ticketCode || `ES-${reg.registrationId}`}</b>
                    {reg.isGroupRegistration && reg.teamName ? ` · Team: ${reg.teamName} (${reg.teamSize || 1})` : ''}
                    {reg.checkedInAt ? ' · Checked in' : ''}
                  </p>
                </div>
                <span className={reg.registrationStatus === 'REGISTERED' ? 'es-pill-blue' : 'es-pill-yellow'}>
                  {reg.registrationStatus}
                </span>
                <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
                  {reg.registrationStatus === 'REGISTERED' && (
                    <>
                      <button type="button" className="es-btn es-btn-primary es-btn-sm" onClick={() => void openTicketPass(reg)}>
                        <QrCode size={13} /> Pass & QR
                      </button>
                      <button
                        type="button"
                        className="es-btn es-btn-outline es-btn-sm"
                        onClick={() => downloadCalendarInvite({
                          eventName: reg.eventName,
                          venue: reg.venue,
                          eventDate: reg.eventDate,
                          startTime: reg.startTime,
                          endTime: reg.endTime,
                        })}
                      >
                        <CalendarPlus size={13} /> Calendar
                      </button>
                      <button type="button" className="es-btn es-btn-outline es-btn-sm" onClick={() => setFeedbackReg(reg)}>
                        <Star size={13} /> Review
                      </button>
                      <button
                        type="button"
                        className="es-btn es-btn-outline es-btn-sm"
                        disabled={reconcileBusyId === reg.registrationId}
                        onClick={() => void handleReconcilePayment(reg.registrationId)}
                      >
                        <RefreshCw size={13} /> {reconcileBusyId === reg.registrationId ? 'Syncing...' : 'Verify Payment'}
                      </button>
                      <button type="button" className="es-btn es-btn-danger es-btn-sm" onClick={() => handleCancelReg(reg.registrationId)}>
                        Cancel
                      </button>
                    </>
                  )}
                  {reg.registrationStatus === 'PAYMENT_PENDING' && (
                    <>
                      <button type="button" className="es-btn es-btn-primary es-btn-sm" onClick={() => handleRazorpayPay(reg.registrationId)}>
                        Pay Now
                      </button>
                      <button
                        type="button"
                        className="es-btn es-btn-yellow es-btn-sm"
                        onClick={async () => {
                          setActiveEvent({ eventId: reg.eventId || 0, eventName: reg.eventName || 'Event' });
                          setPendingReg(reg);
                          await handleShowUpiQr(reg.registrationId);
                        }}
                      >
                        <QrCode size={13} /> UPI QR
                      </button>
                      <button
                        type="button"
                        className="es-btn es-btn-outline es-btn-sm"
                        disabled={reconcileBusyId === reg.registrationId}
                        onClick={() => void handleReconcilePayment(reg.registrationId)}
                      >
                        <RefreshCw size={13} /> {reconcileBusyId === reg.registrationId ? 'Syncing...' : 'Verify Payment'}
                      </button>
                      <button type="button" className="es-btn es-btn-danger es-btn-sm" onClick={() => handleCancelReg(reg.registrationId)}>
                        Cancel
                      </button>
                    </>
                  )}
                </div>
              </article>
            ))
          )}
        </div>
      )}

      {!discoveryOnly && tab === 'payments' && (
        <div className="registration-list">
          {payments.length === 0 ? (
            <div className="empty-state">
              <span className="empty-icon"><CreditCard size={18} /></span>
              <h3>No payments recorded</h3>
              <p>Your paid event transactions and refund statuses appear here.</p>
            </div>
          ) : (
            payments.map((p) => (
              <article className="registration-card" key={p.paymentId} style={{ flexWrap: 'wrap' }}>
                <div className="registration-icon"><CreditCard size={18} /></div>
                <div>
                  <h3>₹{p.amount} — {p.eventName || `Payment #${p.paymentId}`}</h3>
                  <p>
                    Status: <b>{p.paymentStatus}</b> · Refund: {p.refundStatus || 'NOT_REQUESTED'}
                    {p.razorpayPaymentId ? ` · Txn: ${p.razorpayPaymentId}` : ''}
                    {p.refundTransactionId ? ` · Refund Txn: ${p.refundTransactionId}` : ''}
                    {p.refundReason ? ` · Note: ${p.refundReason}` : ''}
                  </p>
                </div>
                {p.paymentStatus === 'SUCCESS' && (!p.refundStatus || p.refundStatus === 'NOT_REQUESTED') && (
                  <button type="button" className="es-btn es-btn-yellow es-btn-sm" onClick={() => handleRequestRefund(p.paymentId)}>
                    Request Refund
                  </button>
                )}
              </article>
            ))
          )}
        </div>
      )}

      {!discoveryOnly && tab === 'proposals' && (
        <div style={{ display: 'grid', gap: '20px' }}>
          <form className="es-card" onSubmit={handleSubmitProposal}>
            <h2 style={{ margin: '0 0 14px', fontSize: '18px', display: 'flex', alignItems: 'center', gap: '8px' }}>
              <PlusCircle size={18} color="#0D99FF" /> Propose a College Event
            </h2>
            <div className="es-form-grid">
              <label className="es-field">Event Name<input className="es-input" required value={propForm.eventName} onChange={(e) => setPropForm({ ...propForm, eventName: e.target.value })} /></label>
              <label className="es-field">Venue<input className="es-input" required value={propForm.venue} onChange={(e) => setPropForm({ ...propForm, venue: e.target.value })} /></label>
              <label className="es-field">
                Reviewing College {user.collegeName ? '(Your College)' : ''}
                {user.collegeName && propForm.collegeId ? (
                  <input className="es-input" readOnly value={user.collegeName} />
                ) : (
                  <select className="es-select" required={!user.collegeName} value={propForm.collegeId} onChange={(e) => setPropForm({ ...propForm, collegeId: e.target.value })}>
                    <option value="">Select college</option>
                    {colleges.map((c) => <option key={c.collegeId} value={c.collegeId}>{c.collegeName}</option>)}
                  </select>
                )}
              </label>
              <label className="es-field">
                Department {user.department ? '(Your Department)' : ''}
                <input
                  className="es-input"
                  required
                  readOnly={Boolean(user.department)}
                  value={user.department || propForm.department}
                  onChange={(e) => setPropForm({ ...propForm, department: e.target.value })}
                />
              </label>
              <label className="es-field">
                Category
                <select className="es-select" required value={propForm.categoryId} onChange={(e) => setPropForm({ ...propForm, categoryId: e.target.value })}>
                  <option value="">Select category</option>
                  {categories.map((c) => <option key={c.categoryId} value={c.categoryId}>{c.categoryName}</option>)}
                </select>
              </label>
              <label className="es-field">Capacity<input type="number" min={1} className="es-input" required value={propForm.capacity} onChange={(e) => setPropForm({ ...propForm, capacity: Number(e.target.value) })} /></label>
              <label className="es-field">
                Event Date
                <input
                  type="date"
                  className="es-input"
                  required
                  value={propForm.eventDate}
                  onChange={(e) => {
                    const nextDate = e.target.value;
                    setPropForm((prev) => ({
                      ...prev,
                      eventDate: nextDate,
                      registrationEnd: nextDate ? defaultRegEnd(nextDate) : prev.registrationEnd,
                    }));
                  }}
                />
              </label>
              <label className="es-field">Helpline Phone<input className="es-input" value={propForm.organizerPhone} onChange={(e) => setPropForm({ ...propForm, organizerPhone: e.target.value })} placeholder="10-digit mobile" /></label>
              <label className="es-field">Start Time<input type="time" className="es-input" required value={propForm.startTime} onChange={(e) => setPropForm({ ...propForm, startTime: e.target.value })} /></label>
              <label className="es-field">End Time<input type="time" className="es-input" required value={propForm.endTime} onChange={(e) => setPropForm({ ...propForm, endTime: e.target.value })} /></label>
              <label className="es-field">Registration Opens<input type="datetime-local" className="es-input" required value={propForm.registrationStart} onChange={(e) => setPropForm({ ...propForm, registrationStart: e.target.value })} /></label>
              <label className="es-field">Registration Closes<input type="datetime-local" className="es-input" required value={propForm.registrationEnd} onChange={(e) => setPropForm({ ...propForm, registrationEnd: e.target.value })} /></label>
              <label className="es-field">
                Event Type
                <select className="es-select" value={propForm.eventType} onChange={(e) => setPropForm({ ...propForm, eventType: e.target.value })}>
                  <option value="FREE">FREE</option>
                  <option value="PAID">PAID</option>
                </select>
              </label>
              <label className="es-field" style={{ justifyContent: 'flex-end' }}>
                <span style={{ display: 'flex', gap: '8px', alignItems: 'center' }}>
                  <input type="checkbox" checked={propForm.allowGroupRegistration} onChange={(e) => setPropForm({ ...propForm, allowGroupRegistration: e.target.checked })} />
                  Allow Team / Group Registration
                </span>
              </label>
              {propForm.allowGroupRegistration && (
                <label className="es-field">Max Team Size<input type="number" min={2} max={20} className="es-input" value={propForm.maxGroupSize} onChange={(e) => setPropForm({ ...propForm, maxGroupSize: Number(e.target.value) })} /></label>
              )}
              {propForm.eventType === 'PAID' && (
                <>
                  <label className="es-field">Fee (INR)<input type="number" min={1} className="es-input" required value={propForm.registrationFee} onChange={(e) => setPropForm({ ...propForm, registrationFee: Number(e.target.value) })} /></label>
                  <label className="es-field span-2">Event UPI ID<input className="es-input" required value={propForm.upiId} onChange={(e) => setPropForm({ ...propForm, upiId: e.target.value })} placeholder="club@upi" /></label>
                </>
              )}
              <div className="es-field span-2">
                <span>Event Cover / Poster Image (optional)</span>
                <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', alignItems: 'center' }}>
                  <input
                    ref={propBannerRef}
                    type="file"
                    accept="image/*"
                    className="es-input"
                    style={{ flex: 1, minWidth: '210px' }}
                    onChange={async (e) => {
                      const f = e.target.files?.[0];
                      if (!f) return;
                      try {
                        const { data } = await profileApi.uploadMedia(f);
                        setPropForm((p) => ({ ...p, eventImage: data.secureUrl || data.url || '' }));
                        setNotice('Event poster uploaded! Analyzing poster details...');
                        try {
                          const { data: parsed } = await aiApi.parsePoster(f);
                          setPropForm((p) => ({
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
                          setNotice('Event poster uploaded!');
                        }
                      } catch {
                        setError('Image upload requires Cloudinary configuration on the backend.');
                      }
                    }}
                  />
                  {propForm.eventImage && (
                    <button
                      type="button"
                      className="es-btn es-btn-danger es-btn-sm"
                      onClick={() => {
                        setPropForm((p) => ({ ...p, eventImage: '' }));
                        if (propBannerRef.current) propBannerRef.current.value = '';
                        setNotice('Banner image removed.');
                      }}
                    >
                      <Trash2 size={13} /> Delete Banner Image
                    </button>
                  )}
                </div>
                {propForm.eventImage && (
                  <img
                    src={propForm.eventImage}
                    alt="Preview"
                    style={{ marginTop: '8px', maxHeight: '220px', width: '100%', borderRadius: '10px', objectFit: 'contain', background: '#F8FAFC' }}
                  />
                )}
              </div>
              <label className="es-field span-2">Description<textarea className="es-textarea" rows={3} required value={propForm.description} onChange={(e) => setPropForm({ ...propForm, description: e.target.value })} /></label>
            </div>
            <div style={{ marginTop: '14px', display: 'flex', justifyContent: 'flex-end' }}>
              <button type="submit" className="es-btn es-btn-primary">Submit Proposal</button>
            </div>
          </form>

          <div className="registration-list">
            {proposals.map((p) => (
              <article key={p.eventId} className="registration-card">
                <div className="registration-icon"><CalendarDays size={18} /></div>
                <div>
                  <h3>{p.eventName}</h3>
                  <p>{p.eventDate} · {p.venue} {p.approvalNote ? `· Note: ${p.approvalNote}` : ''}</p>
                </div>
                <span className={p.approvalStatus === 'APPROVED' ? 'es-pill-blue' : 'es-pill-yellow'}>{p.approvalStatus || 'PENDING'}</span>
              </article>
            ))}
          </div>
        </div>
      )}

      {/* EVENT DETAIL & REGISTRATION MODAL */}
      {activeEvent && (
        <div className="es-modal-backdrop">
          <div className="es-modal">
            <div className="es-modal-head">
              <div>
                <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
                  <span className="es-pill-yellow">{activeEvent.categoryName || 'EVENT'}</span>
                  {activeEvent.allowGroupRegistration && <span className="es-pill-blue">TEAM (MAX {activeEvent.maxGroupSize || 5})</span>}
                  {activeEvent.totalReviews && activeEvent.totalReviews > 0 ? (
                    <span className="es-pill-yellow">★ {activeEvent.averageRating} ({activeEvent.totalReviews})</span>
                  ) : null}
                </div>
                <h2>{activeEvent.eventName}</h2>
              </div>
              <button type="button" className="es-modal-close" onClick={() => setActiveEvent(null)}><X size={16} /></button>
            </div>
            <div className="es-modal-body">
              {error && <div className="es-notice es-notice-error">{error}</div>}
              {activeEvent.eventImage && (
                <ProgressiveImage src={activeEvent.eventImage} alt={activeEvent.eventName} eager style={{ width: '100%', maxHeight: '320px', objectFit: 'contain', background: '#F8FAFC', borderRadius: '12px', marginBottom: '12px' }} />
              )}
              <p style={{ margin: '0 0 12px', fontSize: '13px', color: '#475569' }}>{activeEvent.description}</p>
              {(() => {
                const info = getRegistrationStatusInfo(activeEvent);
                return (
                  <div className="es-notice es-notice-warn" style={{ margin: '0 0 12px', padding: '9px 12px' }}>
                    <span><strong>{info.label}:</strong> {info.detail}</span>
                  </div>
                );
              })()}
              <div style={{ display: 'flex', gap: '12px', flexWrap: 'wrap', fontSize: '12px', marginBottom: '12px', color: '#0F172A' }}>
                <span><CalendarDays size={14} style={{ verticalAlign: 'middle' }} /> {activeEvent.eventDate || 'TBA'}{activeEvent.startTime ? ` · ${activeEvent.startTime.slice(0, 5)}` : ''}</span>
                <span><MapPin size={14} style={{ verticalAlign: 'middle' }} /> {activeEvent.venue || 'Campus'}</span>
                {activeEvent.organizerPhone && <span><Phone size={14} style={{ verticalAlign: 'middle' }} /> {activeEvent.organizerPhone}</span>}
                {availability && <span className="es-pill-blue">{availability.availableSeats} / {availability.capacity} seats left</span>}
              </div>

              <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', marginBottom: '14px' }}>
                <button type="button" className="es-btn es-btn-outline es-btn-sm" onClick={(e) => void shareEventLink(activeEvent, e)}>
                  <Share2 size={13} /> Share Link
                </button>
                <button type="button" className="es-btn es-btn-outline es-btn-sm" onClick={() => downloadCalendarInvite(activeEvent)}>
                  <CalendarPlus size={13} /> Add to Calendar
                </button>
                <button type="button" className="es-btn es-btn-outline es-btn-sm" onClick={() => toggleSaveEvent(activeEvent.eventId)}>
                  <Bookmark size={13} fill={savedIds.includes(activeEvent.eventId) ? '#FFD438' : 'none'} />
                  {savedIds.includes(activeEvent.eventId) ? 'Saved' : 'Save'}
                </button>
              </div>

              {pendingReg ? (
                <div className="es-card" style={{ background: '#F3FAFF', borderColor: '#BFE5FF' }}>
                  <h3 style={{ margin: '0 0 8px' }}>Complete Paid Registration</h3>
                  <p style={{ fontSize: '12px', margin: '0 0 12px', color: '#334155' }}>
                    Choose Razorpay for instant verification, or scan the official Event UPI QR code.
                  </p>
                  <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
                    <button type="button" className="es-btn es-btn-primary" onClick={() => handleRazorpayPay(pendingReg.registrationId)}>
                      Pay with Razorpay
                    </button>
                    <button type="button" className="es-btn es-btn-yellow" onClick={() => handleShowUpiQr(pendingReg.registrationId)}>
                      <QrCode size={14} /> Show UPI QR
                    </button>
                    <button
                      type="button"
                      className="es-btn es-btn-outline"
                      disabled={reconcileBusyId === pendingReg.registrationId}
                      onClick={() => void handleReconcilePayment(pendingReg.registrationId)}
                    >
                      <RefreshCw size={14} /> {reconcileBusyId === pendingReg.registrationId ? 'Syncing...' : 'Verify / Sync Payment'}
                    </button>
                  </div>
                  {upiQr && (
                    <div style={{ marginTop: '14px', textAlign: 'center', background: '#FFFFFF', padding: '14px', borderRadius: '12px', border: '1px solid #CBD5E1' }}>
                      <img src={upiQr.qrCodeDataUrl} alt="UPI Payment QR" style={{ width: '180px', height: '180px' }} />
                      <div style={{ fontSize: '12px', fontWeight: 700, marginTop: '6px' }}>UPI: {upiQr.upiId} · ₹{upiQr.amount}</div>
                      <p style={{ fontSize: '11px', color: '#64748B', margin: '6px 0' }}>{upiQr.verificationMessage}</p>
                      <a href={upiQr.qrCodeDataUrl} download={`upi-qr-${upiQr.registrationId}.png`} className="es-btn es-btn-outline es-btn-sm">
                        <Download size={13} /> Download QR
                      </a>
                    </div>
                  )}
                </div>
              ) : isAdminUser ? (
                <div className="es-notice es-notice-warn">Administrator accounts are controllers and cannot register for events.</div>
              ) : (
                <form onSubmit={handleRegister} style={{ display: 'grid', gap: '10px' }}>
                  {activeEvent.allowGroupRegistration && (
                    <label style={{ display: 'flex', gap: '8px', alignItems: 'center', fontSize: '12px', fontWeight: 700 }}>
                      <input type="checkbox" checked={isGroup} onChange={(e) => setIsGroup(e.target.checked)} />
                      Register as a Group / Team (max {activeEvent.maxGroupSize || 5})
                    </label>
                  )}
                  {isGroup && (
                    <div className="es-form-grid">
                      <label className="es-field">Team Name<input className="es-input" required value={teamName} onChange={(e) => setTeamName(e.target.value)} /></label>
                      <label className="es-field">Team Size<input type="number" min={2} max={activeEvent.maxGroupSize || 5} className="es-input" required value={teamSize} onChange={(e) => setTeamSize(Number(e.target.value))} /></label>
                      <label className="es-field span-2">Team Members<input className="es-input" required value={teamMembers} onChange={(e) => setTeamMembers(e.target.value)} placeholder="Comma-separated names" /></label>
                    </div>
                  )}
                  <button
                    type="submit"
                    className="es-btn es-btn-primary"
                    disabled={regBusy || getRegistrationStatusInfo(activeEvent).state !== 'ONGOING'}
                  >
                    {regBusy
                      ? 'Registering...'
                      : getRegistrationStatusInfo(activeEvent).state === 'UPCOMING'
                        ? getRegistrationStatusInfo(activeEvent).detail
                        : getRegistrationStatusInfo(activeEvent).state === 'CLOSED'
                          ? 'Registration Closed'
                          : activeEvent.registrationFee && activeEvent.registrationFee > 0
                            ? `Register (₹${activeEvent.registrationFee})`
                            : 'Confirm Free Registration'}
                  </button>
                </form>
              )}

              {eventReviews.length > 0 && (
                <div style={{ marginTop: '16px', paddingTop: '12px', borderTop: '1px solid #E2E8F0' }}>
                  <strong style={{ fontSize: '12px' }}>Reviews ({eventReviews.length})</strong>
                  {eventReviews.slice(0, 4).map((r, i) => (
                    <div key={i} style={{ fontSize: '11px', color: '#475569', marginTop: '6px' }}>
                      ★ {r.rating}/5 {r.userName ? `· ${r.userName}` : ''} — {r.comment || 'Great event'}
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        </div>
      )}

      {/* PRINTABLE TICKET MODAL */}
      {ticketModal && (
        <div className="es-modal-backdrop">
          <div className="es-modal" id="printable-ticket" style={{ maxWidth: '420px' }}>
            <div className="es-modal-head">
              <div>
                <span className="es-pill-yellow">OFFICIAL ENTRY PASS</span>
                <h2>{ticketModal.eventName}</h2>
              </div>
              <button type="button" className="es-modal-close no-print" onClick={() => setTicketModal(null)}><X size={16} /></button>
            </div>
            <div className="es-modal-body" style={{ textAlign: 'center' }}>
              <div style={{ display: 'inline-block', padding: '12px', borderRadius: '14px', border: '2px solid #0D99FF', background: '#F3FAFF', marginBottom: '12px' }}>
                {ticketQrLoading ? (
                  <div style={{ width: '160px', height: '160px', display: 'grid', placeItems: 'center', fontSize: '11px', color: '#0877CC' }}>Generating QR...</div>
                ) : ticketQrUrl ? (
                  <img src={ticketQrUrl} alt="Entry Pass QR Code" style={{ width: '160px', height: '160px', display: 'block', borderRadius: '8px' }} />
                ) : (
                  <QrCode size={96} color="#0877CC" />
                )}
              </div>
              <div style={{ fontFamily: 'monospace', fontSize: '16px', fontWeight: 800, color: '#0877CC', marginBottom: '12px' }}>
                {ticketModal.ticketCode || `ES-${ticketModal.registrationId}`}
              </div>
              <div style={{ textAlign: 'left', background: '#F8FAFC', padding: '12px', borderRadius: '10px', fontSize: '12px', display: 'grid', gap: '4px', marginBottom: '14px' }}>
                <div><strong>Ticket ID:</strong> {ticketModal.ticketCode || `ES-${ticketModal.registrationId}`}</div>
                <div><strong>Event:</strong> {ticketModal.eventName}</div>
                <div><strong>Participant:</strong> {ticketModal.participantName || user.name}</div>
                {ticketModal.participantEmail && <div><strong>Email:</strong> {ticketModal.participantEmail}</div>}
                {(ticketModal.participantCollege || user.collegeName) && <div><strong>College:</strong> {ticketModal.participantCollege || user.collegeName}</div>}
                <div><strong>Date &amp; Time:</strong> {ticketModal.eventDate || 'TBA'}{ticketModal.startTime ? ` · ${ticketModal.startTime.slice(0, 5)}` : ''}</div>
                <div><strong>Venue:</strong> {ticketModal.venue || 'Campus'}</div>
                <div><strong>Type / Fee:</strong> {ticketModal.eventType === 'PAID' ? `Paid (₹${ticketModal.registrationFee})` : 'Free'}</div>
                <div><strong>Status:</strong> {ticketModal.checkedInAt ? `Checked In (${ticketModal.checkedInAt})` : ticketModal.registrationStatus || 'CONFIRMED'}</div>
                {ticketModal.isGroupRegistration && ticketModal.teamName && (
                  <div><strong>Team:</strong> {ticketModal.teamName} ({ticketModal.teamSize || 1} members){ticketModal.teamMembers ? ` — ${ticketModal.teamMembers}` : ''}</div>
                )}
              </div>
              <div className="no-print" style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
                <button type="button" className="es-btn es-btn-yellow" style={{ flex: 1 }} disabled={emailBusyId === ticketModal.registrationId} onClick={() => handleEmailReceipt(ticketModal.registrationId)}>
                  <Mail size={14} /> {emailBusyId === ticketModal.registrationId ? 'Sending...' : 'Email Receipt'}
                </button>
                {ticketQrUrl && (
                  <a href={ticketQrUrl} download={`pass-${ticketModal.ticketCode || ticketModal.registrationId}.png`} className="es-btn es-btn-outline">
                    <Download size={14} /> QR
                  </a>
                )}
                <button type="button" className="es-btn es-btn-primary" style={{ flex: 1 }} onClick={() => window.print()}>
                  <Download size={14} /> Print / PDF
                </button>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* FEEDBACK MODAL */}
      {feedbackReg && (
        <div className="es-modal-backdrop">
          <div className="es-modal" style={{ maxWidth: '440px' }}>
            <div className="es-modal-head">
              <div>
                <span className="es-pill-yellow">EVENT FEEDBACK</span>
                <h2>{feedbackReg.eventName}</h2>
              </div>
              <button type="button" className="es-modal-close" onClick={() => setFeedbackReg(null)}><X size={16} /></button>
            </div>
            <form className="es-modal-body" onSubmit={handleSubmitFeedback} style={{ display: 'grid', gap: '10px' }}>
              <label className="es-field">Overall Rating (1-5)<input type="number" min={1} max={5} className="es-input" value={fbForm.rating} onChange={(e) => setFbForm({ ...fbForm, rating: Number(e.target.value) })} /></label>
              <label className="es-field">Organization (1-5)<input type="number" min={1} max={5} className="es-input" value={fbForm.organizationRating} onChange={(e) => setFbForm({ ...fbForm, organizationRating: Number(e.target.value) })} /></label>
              <label className="es-field">Speaker / Content (1-5)<input type="number" min={1} max={5} className="es-input" value={fbForm.speakerRating} onChange={(e) => setFbForm({ ...fbForm, speakerRating: Number(e.target.value) })} /></label>
              <label className="es-field">Facilities (1-5)<input type="number" min={1} max={5} className="es-input" value={fbForm.facilitiesRating} onChange={(e) => setFbForm({ ...fbForm, facilitiesRating: Number(e.target.value) })} /></label>
              <label className="es-field">Comment<textarea className="es-textarea" rows={3} value={fbForm.comment} onChange={(e) => setFbForm({ ...fbForm, comment: e.target.value })} placeholder="Share your experience..." /></label>
              <button type="submit" className="es-btn es-btn-primary">Submit Feedback</button>
            </form>
          </div>
        </div>
      )}
    </main>
  );
}
