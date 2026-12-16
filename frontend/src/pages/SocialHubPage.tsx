import { useEffect, useRef, useState, type FormEvent } from 'react';
import {
  Bell,
  Bookmark,
  CalendarDays,
  Check,
  Heart,
  Home,
  Image as ImageIcon,
  MessageCircle,
  MessageSquare,
  MoreVertical,
  Plus,
  PlusSquare,
  Search,
  Send,
  Share2,
  Trash2,
  UserCheck,
  UserPlus,
  UserRound,
  Users,
  X,
} from 'lucide-react';
import { eventsApi, notificationsApi, profileApi, socialApi, type EventItem, type NotificationItem } from '../api/eventSphereApi';
import ProgressiveImage from '../components/ProgressiveImage';
import SkeletonLoader from '../components/SkeletonLoader';

export default function SocialHubPage({
  user,
  onUserUpdated: _onUserUpdated,
  onOpenEvent,
}: {
  user: any;
  onUserUpdated?: (updated: any) => void;
  onOpenEvent?: (eventId: number) => void;
}) {
  const isAdmin = user?.role?.toUpperCase() === 'ADMIN' || Boolean(user?.adminScope && user?.adminScope !== 'NONE');

  const [tab, setTab] = useState<'feed' | 'saved' | 'people' | 'requests' | 'messages' | 'profile'>('feed');
  const [_usernameInput, setUsernameInput] = useState(user?.username || '');
  const [myUsername, setMyUsername] = useState(user?.username || '');
  const [posts, setPosts] = useState<any[]>([]);
  const [feedLoading, setFeedLoading] = useState(true);
  const [feedPage, setFeedPage] = useState(0);
  const [feedHasMore, setFeedHasMore] = useState(true);
  const [loadingMorePosts, setLoadingMorePosts] = useState(false);
  const feedSentinelRef = useRef<HTMLDivElement | null>(null);
  const [events, setEvents] = useState<EventItem[]>([]);
  const [people, setPeople] = useState<any[]>([]);
  const [peopleQuery, setPeopleQuery] = useState('');
  const [followRequests, setFollowRequests] = useState<any[]>([]);
  const [socialAlerts, setSocialAlerts] = useState<NotificationItem[]>([]);
  const [viewedProfile, setViewedProfile] = useState<any>(null);
  const [conversations, setConversations] = useState<any[]>([]);
  const [activeConv, setActiveConv] = useState<any>(null);
  const [messages, setMessages] = useState<any[]>([]);
  const [msgText, setMsgText] = useState('');
  const [content, setContent] = useState('');
  const [mediaUrl, setMediaUrl] = useState('');
  const [mediaType, setMediaType] = useState('IMAGE');
  const [taggedEventId, setTaggedEventId] = useState('');
  const [openCommentsFor, setOpenCommentsFor] = useState<number | null>(null);
  const [commentsByPost, setCommentsByPost] = useState<Record<number, any[]>>({});
  const [commentText, setCommentText] = useState('');
  const [showGroup, setShowGroup] = useState(false);
  const [groupTitle, setGroupTitle] = useState('');
  const [groupMembers, setGroupMembers] = useState<number[]>([]);
  const [followListModal, setFollowListModal] = useState<{ title: string; items: any[] } | null>(null);
  const [showProfileMenu, setShowProfileMenu] = useState(false);
  const [notice, setNotice] = useState('');
  const [error, setError] = useState('');

  const loadFeed = async (savedOnly = false, page = 0, append = false) => {
    if (append) {
      setLoadingMorePosts(true);
    } else {
      setFeedLoading(true);
    }
    try {
      const { data } = await socialApi.getFeed({ page, size: 8, savedOnly });
      const incoming = Array.isArray(data?.items) ? data.items : [];
      setPosts((prev) => (append ? [...prev, ...incoming] : incoming));
      setFeedPage(page);
      setFeedHasMore(Boolean(data?.hasMore));
    } catch (err: any) {
      setError(err.response?.data?.message || 'Could not load community feed.');
    } finally {
      setFeedLoading(false);
      setLoadingMorePosts(false);
    }
  };

  const loadPeople = async (q = '') => {
    try {
      const { data } = await socialApi.searchProfiles(q);
      setPeople(Array.isArray(data) ? data : []);
    } catch {
      setPeople([]);
    }
  };

  const loadRequestsAndAlerts = async () => {
    const [reqRes, notifRes] = await Promise.allSettled([
      socialApi.getFollowRequests(),
      notificationsApi.getAll(),
    ]);
    if (reqRes.status === 'fulfilled') setFollowRequests(Array.isArray(reqRes.value.data) ? reqRes.value.data : []);
    if (notifRes.status === 'fulfilled') {
      const all = Array.isArray(notifRes.value.data) ? notifRes.value.data : [];
      setSocialAlerts(
        all.filter((n) => ['LIKE', 'COMMENT', 'FOLLOW_REQUEST', 'FOLLOW_ACCEPTED', 'DIRECT_MESSAGE', 'GROUP_CHAT'].includes(n.notificationType || '')).slice(0, 20)
      );
    }
  };

  const loadConversations = async () => {
    try {
      const { data } = await socialApi.getConversations();
      setConversations(Array.isArray(data) ? data : []);
    } catch {
      setConversations([]);
    }
  };

  const openUserProfile = async (userId: number) => {
    setError('');
    try {
      const { data } = await socialApi.getProfile(userId);
      setViewedProfile(data);
      setTab('profile');
    } catch (err: any) {
      setError(err.response?.data?.message || 'Could not load profile.');
    }
  };

  useEffect(() => {
    if (!isAdmin) eventsApi.getAll().then(({ data }) => setEvents(Array.isArray(data) ? data : [])).catch(() => {});
    socialApi
      .getFeed({ page: 0, size: 8, savedOnly: false })
      .then(({ data }) => {
        setPosts(Array.isArray(data?.items) ? data.items : []);
        setFeedPage(0);
        setFeedHasMore(Boolean(data?.hasMore));
      })
      .catch(() => {})
      .finally(() => setFeedLoading(false));
    socialApi.searchProfiles('').then(({ data }) => setPeople(Array.isArray(data) ? data : [])).catch(() => {});
    socialApi.getFollowRequests().then(({ data }) => setFollowRequests(Array.isArray(data) ? data : [])).catch(() => {});
    if (user?.userId) {
      socialApi.getProfile(user.userId).then(({ data }) => {
        setViewedProfile(data);
        if (data?.username) {
          setMyUsername(data.username);
          setUsernameInput(data.username);
        }
      }).catch(() => {});
    }
  }, [isAdmin, user?.userId]);

  useEffect(() => {
    if (tab === 'feed') {
      socialApi
        .getFeed({ page: 0, size: 8, savedOnly: false })
        .then(({ data }) => {
          setPosts(Array.isArray(data?.items) ? data.items : []);
          setFeedPage(0);
          setFeedHasMore(Boolean(data?.hasMore));
        })
        .catch(() => {})
        .finally(() => setFeedLoading(false));
    } else if (tab === 'saved') {
      socialApi
        .getFeed({ page: 0, size: 8, savedOnly: true })
        .then(({ data }) => {
          setPosts(Array.isArray(data?.items) ? data.items : []);
          setFeedPage(0);
          setFeedHasMore(Boolean(data?.hasMore));
        })
        .catch(() => {})
        .finally(() => setFeedLoading(false));
    } else if (tab === 'people') socialApi.searchProfiles('').then(({ data }) => setPeople(Array.isArray(data) ? data : [])).catch(() => {});
    else if (tab === 'requests') {
      const timer = window.setTimeout(() => { void loadRequestsAndAlerts(); }, 0);
      return () => window.clearTimeout(timer);
    } else if (tab === 'messages') socialApi.getConversations().then(({ data }) => setConversations(Array.isArray(data) ? data : [])).catch(() => {});
    else if (tab === 'profile' && user?.userId && !viewedProfile) {
      socialApi.getProfile(user.userId).then(({ data }) => setViewedProfile(data)).catch(() => {});
    }
  }, [tab, user?.userId, viewedProfile]);

  useEffect(() => {
    if ((tab !== 'feed' && tab !== 'saved') || !feedHasMore || feedLoading || loadingMorePosts) return;
    const node = feedSentinelRef.current;
    if (!node) return;
    const observer = new IntersectionObserver(
      (entries) => {
        if (entries[0]?.isIntersecting) {
          void loadFeed(tab === 'saved', feedPage + 1, true);
        }
      },
      { rootMargin: '400px 0px' }
    );
    observer.observe(node);
    return () => observer.disconnect();
  }, [tab, feedHasMore, feedLoading, loadingMorePosts, feedPage]);

  useEffect(() => {
    if (tab !== 'messages' || !activeConv) return;
    const interval = window.setInterval(() => {
      socialApi.getMessages(activeConv.conversationId)
        .then(({ data }) => { if (Array.isArray(data)) setMessages(data); })
        .catch(() => {});
    }, 8000);
    return () => window.clearInterval(interval);
  }, [tab, activeConv]);

  const openFollowList = async (kind: 'followers' | 'following', userId: number) => {
    try {
      const { data } = kind === 'followers' ? await socialApi.getFollowers(userId) : await socialApi.getFollowing(userId);
      setFollowListModal({
        title: kind === 'followers' ? 'Followers' : 'Following',
        items: Array.isArray(data) ? data : [],
      });
    } catch {
      setError(`Could not load ${kind}.`);
    }
  };



  const handleUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setError('');
    try {
      const { data } = await profileApi.uploadMedia(file);
      setMediaUrl(data.secureUrl || data.url || '');
      setMediaType(file.type.startsWith('video/') ? 'VIDEO' : 'IMAGE');
      setNotice('Media attached.');
    } catch (err: any) {
      setError(err.response?.data?.message || 'Media upload requires Cloudinary configuration on the backend.');
    }
  };

  const handlePost = async (e: FormEvent) => {
    e.preventDefault();
    if (!content.trim()) return;
    setError('');
    try {
      await socialApi.createPost({
        content: content.trim(),
        mediaUrl: mediaUrl.trim() || null,
        mediaType: mediaUrl.trim() ? mediaType : 'NONE',
        eventId: taggedEventId ? Number(taggedEventId) : null,
      });
      setContent('');
      setMediaUrl('');
      setTaggedEventId('');
      setNotice('Post published!');
      loadFeed(false);
    } catch (err: any) {
      setError(err.response?.data?.message || 'Could not publish post.');
    }
  };

  const handleLike = async (postId: number) => {
    try {
      const { data } = await socialApi.toggleLike(postId);
      setPosts((prev) => prev.map((p) => (p.postId === postId ? { ...p, likedByMe: data.liked, likeCount: data.likeCount } : p)));
    } catch (err: any) {
      setError(err.response?.data?.message || 'Could not update like.');
    }
  };

  const handleSave = async (postId: number) => {
    try {
      const { data } = await socialApi.toggleSave(postId);
      setPosts((prev) => prev.map((p) => (p.postId === postId ? { ...p, savedByMe: data.saved } : p)));
      if (tab === 'saved' && !data.saved) setPosts((prev) => prev.filter((p) => p.postId !== postId));
    } catch (err: any) {
      setError(err.response?.data?.message || 'Could not update saved state.');
    }
  };

  const toggleComments = async (postId: number) => {
    if (openCommentsFor === postId) {
      setOpenCommentsFor(null);
      return;
    }
    setOpenCommentsFor(postId);
    try {
      const { data } = await socialApi.getComments(postId);
      setCommentsByPost((prev) => ({ ...prev, [postId]: Array.isArray(data) ? data : [] }));
    } catch {
      setCommentsByPost((prev) => ({ ...prev, [postId]: [] }));
    }
  };

  const handleAddComment = async (postId: number) => {
    if (!commentText.trim()) return;
    try {
      const { data } = await socialApi.addComment(postId, commentText.trim());
      setCommentsByPost((prev) => ({ ...prev, [postId]: [...(prev[postId] || []), data] }));
      setPosts((prev) => prev.map((p) => (p.postId === postId ? { ...p, commentCount: (p.commentCount || 0) + 1 } : p)));
      setCommentText('');
    } catch (err: any) {
      setError(err.response?.data?.message || 'Could not post comment.');
    }
  };

  const handleFollow = async (person: any) => {
    setError('');
    try {
      const { data } =
        person.followStatus === 'ACCEPTED' || person.followStatus === 'PENDING'
          ? await socialApi.unfollow(person.userId)
          : await socialApi.follow(person.userId);
      setPeople((prev) =>
        prev.map((p) =>
          p.userId === person.userId
            ? { ...p, following: data.following, followStatus: data.followStatus, followersCount: data.followersCount }
            : p
        )
      );
      if (viewedProfile?.userId === person.userId) {
        setViewedProfile((vp: any) => ({ ...vp, following: data.following, followStatus: data.followStatus, followersCount: data.followersCount }));
      }
    } catch (err: any) {
      setError(err.response?.data?.message || 'Could not update follow request.');
    }
  };

  const openConv = async (conv: any) => {
    setActiveConv(conv);
    setError('');
    try {
      const { data } = await socialApi.getMessages(conv.conversationId);
      setMessages(Array.isArray(data) ? data : []);
    } catch (err: any) {
      setError(err.response?.data?.message || 'Could not load conversation messages.');
    }
  };

  const startDirect = async (targetUserId: number) => {
    setError('');
    try {
      const { data } = await socialApi.startDirect(targetUserId);
      setTab('messages');
      await loadConversations();
      await openConv(data);
    } catch (err: any) {
      setError(err.response?.data?.message || 'Could not start direct message.');
    }
  };

  const handleSendMsg = async (e: FormEvent) => {
    e.preventDefault();
    if (!activeConv || !msgText.trim()) return;
    setError('');
    try {
      const { data } = await socialApi.sendMessage(activeConv.conversationId, msgText.trim());
      setMessages((prev) => [...prev, data]);
      setMsgText('');
      loadConversations();
    } catch (err: any) {
      setError(err.response?.data?.message || 'Could not send message. Make sure you belong to this conversation.');
    }
  };

  const handleCreateGroup = async (e: FormEvent) => {
    e.preventDefault();
    if (!groupTitle.trim()) return;
    setError('');
    try {
      const { data } = await socialApi.createGroup(groupTitle.trim(), groupMembers);
      setGroupTitle('');
      setGroupMembers([]);
      setShowGroup(false);
      await loadConversations();
      await openConv(data);
    } catch (err: any) {
      setError(err.response?.data?.message || 'Could not create group.');
    }
  };

  return (
    <main className="app-page">
      <header className="dashboard-welcome">
        <div>
          <span className="app-eyebrow">{isAdmin ? 'ADMIN COMMUNITY NETWORK' : 'EVENTSPHERE COMMUNITY'}</span>
          <h1>Social Hub</h1>
          {!myUsername && (
            <p>
              Create your @username in Profile, connect with peers and campus admins, share event thoughts, and message in 1-on-1 or group chats.
            </p>
          )}
        </div>
        <div className="welcome-ticket">
          <Users size={20} />
          <span>
            {myUsername ? `@${myUsername}` : 'Set Handle'}<br />
            <b>{followRequests.length} Requests</b>
          </span>
        </div>
      </header>

      <div style={{ margin: '16px 0' }}>
        <nav className="social-dock" aria-label="Community navigation">
          <button type="button" className={`social-dock-btn ${tab === 'feed' ? 'active' : ''}`} title="Feed" onClick={() => setTab('feed')}>
            <Home size={18} />
          </button>
          <button type="button" className={`social-dock-btn ${tab === 'people' ? 'active' : ''}`} title="Search" onClick={() => setTab('people')}>
            <Search size={18} />
          </button>
          <button
            type="button"
            className="social-dock-btn"
            title="Post"
            onClick={() => {
              setTab('feed');
              window.scrollTo({ top: 0, behavior: 'smooth' });
            }}
          >
            <PlusSquare size={18} />
          </button>
          <button type="button" className={`social-dock-btn ${tab === 'messages' ? 'active' : ''}`} title="Messages" onClick={() => setTab('messages')}>
            <MessageCircle size={18} />
          </button>
          <button
            type="button"
            className={`social-dock-btn ${tab === 'profile' ? 'active' : ''}`}
            title="Profile"
            onClick={() => {
              if (user?.userId) void openUserProfile(user.userId);
              else setTab('profile');
            }}
          >
            <UserRound size={18} />
          </button>
        </nav>
      </div>

      {notice && <div className="es-notice es-notice-success">{notice}</div>}
      {error && <div className="es-notice es-notice-error">{error}</div>}

      {(tab === 'feed' || tab === 'saved') && (
        <>
          {tab === 'feed' && (
            <form className="es-card" onSubmit={handlePost} style={{ marginBottom: '18px' }}>
              <textarea
                className="es-textarea"
                rows={3}
                value={content}
                onChange={(e) => setContent(e.target.value)}
                placeholder="Share a thought, event highlight, or announcement..."
              />
              <div style={{ display: 'flex', flexWrap: 'wrap', gap: '10px', justifyContent: 'space-between', alignItems: 'center', marginTop: '10px' }}>
                <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', alignItems: 'center' }}>
                  {!isAdmin && (
                    <select className="es-select" style={{ width: 'auto' }} value={taggedEventId} onChange={(e) => setTaggedEventId(e.target.value)}>
                      <option value="">Tag event (optional)</option>
                      {events.map((ev) => (
                        <option key={ev.eventId} value={ev.eventId}>{ev.eventName}</option>
                      ))}
                    </select>
                  )}
                  <label className="es-btn es-btn-outline es-btn-sm" style={{ cursor: 'pointer' }}>
                    <ImageIcon size={14} /> Attach Media
                    <input type="file" accept="image/*,video/*" onChange={handleUpload} style={{ display: 'none' }} />
                  </label>
                  {mediaUrl && <span className="es-pill-yellow">Media ready</span>}
                </div>
                <button type="submit" className="es-btn es-btn-primary">
                  <Send size={14} /> Share Post
                </button>
              </div>
            </form>
          )}

          {feedLoading && posts.length === 0 ? (
            <SkeletonLoader cards={3} />
          ) : posts.length === 0 ? (
            <div className="empty-state">
              <h3>{tab === 'saved' ? 'No saved posts' : 'No posts yet'}</h3>
              <p>Be the first to share a thought or event memory.</p>
            </div>
          ) : (
            <>
              <div style={{ display: 'grid', gap: '14px' }}>
                {posts.map((p, idx) => (
                  <article key={p.postId} className="es-card">
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '8px' }}>
                    <button
                      type="button"
                      onClick={() => openUserProfile(p.authorId)}
                      style={{ background: 'none', border: 0, padding: 0, textAlign: 'left', display: 'flex', alignItems: 'center', gap: '10px' }}
                    >
                      <span className="nav-avatar">{(p.authorName || 'U').charAt(0).toUpperCase()}</span>
                      <div>
                        <strong style={{ fontSize: '14px', color: '#0F172A' }}>{p.authorName}</strong>
                        {p.authorUsername && <span style={{ marginLeft: '6px', fontSize: '12px', color: '#0D99FF', fontWeight: 700 }}>@{p.authorUsername}</span>}
                        <div style={{ fontSize: '11px', color: '#64748B' }}>
                          {p.authorCollege || 'EventSphere'} {p.authorDepartment ? `· ${p.authorDepartment}` : ''}
                        </div>
                      </div>
                    </button>
                    {p.authorId === user?.userId && (
                      <button type="button" className="es-btn es-btn-danger es-btn-sm" onClick={() => socialApi.deletePost(p.postId).then(() => loadFeed(tab === 'saved'))}>
                        <Trash2 size={13} />
                      </button>
                    )}
                  </div>
                  {p.eventName && (
                    <div style={{ marginBottom: '8px' }}>
                      <button
                        type="button"
                        className="es-pill-blue"
                        style={{ border: '1px solid #BFE5FF' }}
                        onClick={() => p.eventId && onOpenEvent?.(p.eventId)}
                      >
                        <CalendarDays size={11} /> {p.eventName}
                      </button>
                    </div>
                  )}
                  <p style={{ margin: '0 0 10px', fontSize: '13px', lineHeight: 1.6, whiteSpace: 'pre-wrap' }}>{p.content}</p>
                  {p.mediaUrl && p.mediaType === 'VIDEO' && <video src={p.mediaUrl} controls style={{ width: '100%', maxHeight: '340px', borderRadius: '10px', marginBottom: '10px' }} />}
                  {p.mediaUrl && p.mediaType !== 'VIDEO' && (
                    <ProgressiveImage
                      src={p.mediaUrl}
                      eager={idx < 3}
                      style={{ width: '100%', height: 'auto', maxHeight: '520px', objectFit: 'contain', background: '#F8FAFC', borderRadius: '10px', marginBottom: '10px' }}
                    />
                  )}
                  <div style={{ display: 'flex', gap: '10px', flexWrap: 'wrap', paddingTop: '10px', borderTop: '1px solid #E2E8F0' }}>
                    <button type="button" className="es-btn es-btn-outline es-btn-sm" onClick={() => handleLike(p.postId)}>
                      <Heart size={13} fill={p.likedByMe ? '#0D99FF' : 'none'} /> {p.likeCount || 0}
                    </button>
                    <button type="button" className="es-btn es-btn-outline es-btn-sm" onClick={() => toggleComments(p.postId)}>
                      <MessageSquare size={13} /> {p.commentCount || 0}
                    </button>
                    <button type="button" className="es-btn es-btn-outline es-btn-sm" onClick={() => handleSave(p.postId)}>
                      <Bookmark size={13} fill={p.savedByMe ? '#FFD438' : 'none'} /> {p.savedByMe ? 'Saved' : 'Save'}
                    </button>
                    <button
                      type="button"
                      className="es-btn es-btn-outline es-btn-sm"
                      onClick={() => {
                        navigator.clipboard?.writeText(`${p.authorName}: ${p.content.slice(0, 80)}`);
                        setNotice('Copied post snippet!');
                      }}
                    >
                      <Share2 size={13} /> Share
                    </button>
                  </div>
                  {openCommentsFor === p.postId && (
                    <div style={{ marginTop: '12px', paddingTop: '10px', borderTop: '1px dashed #CBD5E1' }}>
                      {(commentsByPost[p.postId] || []).map((c) => (
                        <div key={c.commentId} style={{ fontSize: '12px', marginBottom: '6px' }}>
                          <strong>{c.authorUsername ? `@${c.authorUsername}` : c.authorName}:</strong> {c.content}
                        </div>
                      ))}
                      <div style={{ display: 'flex', gap: '8px', marginTop: '8px' }}>
                        <input className="es-input" value={commentText} onChange={(e) => setCommentText(e.target.value)} placeholder="Write a comment..." />
                        <button type="button" className="es-btn es-btn-primary es-btn-sm" onClick={() => handleAddComment(p.postId)}>Reply</button>
                      </div>
                    </div>
                  )}
                </article>
              ))}
              </div>
              <div ref={feedSentinelRef} style={{ height: '1px' }} />
              {loadingMorePosts && (
                <div style={{ textAlign: 'center', padding: '14px', fontSize: '12px', color: '#64748B' }}>
                  Loading more posts...
                </div>
              )}
            </>
          )}
        </>
      )}

      {tab === 'people' && (
        <div className="es-card">
          <div style={{ display: 'flex', gap: '8px', marginBottom: '16px' }}>
            <input className="es-input" value={peopleQuery} onChange={(e) => setPeopleQuery(e.target.value)} placeholder="Search by @username, name, college, or department..." />
            <button type="button" className="es-btn es-btn-primary" onClick={() => loadPeople(peopleQuery)}>
              <Search size={14} /> Search
            </button>
          </div>
          <div className="registration-list">
            {people.map((person) => (
              <article key={person.userId} className="registration-card" style={{ flexWrap: 'wrap' }}>
                <button type="button" onClick={() => openUserProfile(person.userId)} style={{ background: 'none', border: 0, padding: 0, textAlign: 'left', display: 'flex', alignItems: 'center', gap: '12px', flex: 1 }}>
                  <div className="registration-icon">{(person.name || 'U').charAt(0)}</div>
                  <div>
                    <h3>{person.name} {person.username && <span style={{ color: '#0D99FF' }}>@{person.username}</span>} <span className={person.role === 'ADMIN' ? 'es-pill-yellow' : 'es-pill-blue'}>{person.role}</span></h3>
                    <p>{person.collegeName || 'EventSphere'} · {person.department || person.role} · {person.followersCount} followers</p>
                  </div>
                </button>
                {person.userId !== user?.userId && (
                  <div style={{ display: 'flex', gap: '6px' }}>
                    <button type="button" className="es-btn es-btn-primary es-btn-sm" onClick={() => handleFollow(person)}>
                      {person.followStatus === 'ACCEPTED' ? <><UserCheck size={13} /> Following</> : person.followStatus === 'PENDING' ? 'Requested' : <><UserPlus size={13} /> Follow</>}
                    </button>
                    <button type="button" className="es-btn es-btn-yellow es-btn-sm" onClick={() => startDirect(person.userId)}>
                      Message
                    </button>
                  </div>
                )}
              </article>
            ))}
          </div>
        </div>
      )}

      {tab === 'requests' && (
        <div style={{ display: 'grid', gap: '18px' }}>
          <section className="es-card">
            <h3 style={{ marginTop: 0, display: 'flex', alignItems: 'center', gap: '8px' }}>
              <UserPlus size={17} color="#0D99FF" /> Follow Requests ({followRequests.length})
            </h3>
            {followRequests.length === 0 ? (
              <p style={{ fontSize: '12px', color: '#64748B' }}>No pending follow requests.</p>
            ) : (
              <div className="registration-list">
                {followRequests.map((req) => (
                  <article key={req.followId} className="registration-card">
                    <div className="registration-icon">{(req.requester?.name || 'U').charAt(0)}</div>
                    <div>
                      <h3>{req.requester?.name} {req.requester?.username && <span style={{ color: '#0D99FF' }}>@{req.requester.username}</span>}</h3>
                      <p>{req.requester?.collegeName || 'EventSphere'} · {req.requester?.department || ''}</p>
                    </div>
                    <button
                      type="button"
                      className="es-btn es-btn-primary es-btn-sm"
                      onClick={() => socialApi.acceptFollowRequest(req.followId).then(() => { setNotice('Follow request accepted!'); loadRequestsAndAlerts(); })}
                    >
                      <Check size={13} /> Accept
                    </button>
                    <button
                      type="button"
                      className="es-btn es-btn-danger es-btn-sm"
                      onClick={() => socialApi.rejectFollowRequest(req.followId).then(() => { setNotice('Follow request declined.'); loadRequestsAndAlerts(); })}
                    >
                      <X size={13} /> Decline
                    </button>
                  </article>
                ))}
              </div>
            )}
          </section>

          <section className="es-card">
            <h3 style={{ marginTop: 0, display: 'flex', alignItems: 'center', gap: '8px' }}>
              <Bell size={17} color="#0D99FF" /> Likes, Comments & Community Activity
            </h3>
            {socialAlerts.length === 0 ? (
              <p style={{ fontSize: '12px', color: '#64748B' }}>Likes, comments, and follow updates will appear here.</p>
            ) : (
              <div className="registration-list">
                {socialAlerts.map((a) => (
                  <article key={a.notificationId} className="registration-card">
                    <div className="registration-icon"><Bell size={15} /></div>
                    <div>
                      <h3>{a.message}</h3>
                      <p>{a.notificationType} · {a.createdAt ? new Date(a.createdAt).toLocaleString() : ''}</p>
                    </div>
                  </article>
                ))}
              </div>
            )}
          </section>
        </div>
      )}

      {tab === 'messages' && (
        <div className="es-chat-layout">
          <div className="es-card">
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '12px' }}>
              <h3 style={{ margin: 0 }}>Chats</h3>
              <button type="button" className="es-btn es-btn-yellow es-btn-sm" onClick={() => setShowGroup(!showGroup)}>
                <Plus size={13} /> Group
              </button>
            </div>
            {showGroup && (
              <form onSubmit={handleCreateGroup} style={{ marginBottom: '12px', padding: '10px', background: '#F3FAFF', borderRadius: '10px', display: 'grid', gap: '8px' }}>
                <input className="es-input" value={groupTitle} onChange={(e) => setGroupTitle(e.target.value)} placeholder="Group title" required />
                <div style={{ maxHeight: '100px', overflowY: 'auto', fontSize: '12px' }}>
                  {people.filter((p) => p.userId !== user?.userId).map((p) => (
                    <label key={p.userId} style={{ display: 'flex', gap: '6px', alignItems: 'center', marginBottom: '4px' }}>
                      <input
                        type="checkbox"
                        checked={groupMembers.includes(p.userId)}
                        onChange={(e) =>
                          setGroupMembers((prev) => (e.target.checked ? [...prev, p.userId] : prev.filter((id) => id !== p.userId)))
                        }
                      />
                      {p.name} {p.username ? `(@${p.username})` : ''}
                    </label>
                  ))}
                </div>
                <button type="submit" className="es-btn es-btn-primary es-btn-sm">Create Group</button>
              </form>
            )}
            <div style={{ display: 'grid', gap: '8px' }}>
              {conversations.map((c) => (
                <button
                  key={c.conversationId}
                  type="button"
                  onClick={() => openConv(c)}
                  className="es-btn es-btn-outline"
                  style={{
                    justifyContent: 'flex-start',
                    flexDirection: 'column',
                    alignItems: 'flex-start',
                    background: activeConv?.conversationId === c.conversationId ? '#EFF6FF' : '#FFFFFF',
                  }}
                >
                  <strong>{c.title}</strong>
                  <small style={{ color: '#64748B', fontWeight: 400 }}>{c.lastMessage || 'No messages yet'}</small>
                </button>
              ))}
            </div>
          </div>

          <div className="es-card" style={{ display: 'flex', flexDirection: 'column', minHeight: '360px' }}>
            {activeConv ? (
              <>
                <h3 style={{ margin: '0 0 12px', paddingBottom: '10px', borderBottom: '1px solid #E2E8F0' }}>{activeConv.title}</h3>
                <div style={{ flex: 1, display: 'flex', flexDirection: 'column', gap: '8px', overflowY: 'auto', marginBottom: '12px' }}>
                  {messages.map((m) => (
                    <div
                      key={m.messageId}
                      style={{
                        alignSelf: m.senderId === user?.userId ? 'flex-end' : 'flex-start',
                        background: m.senderId === user?.userId ? '#0D99FF' : '#FFF9DE',
                        color: m.senderId === user?.userId ? '#FFFFFF' : '#0F172A',
                        padding: '8px 12px',
                        borderRadius: '10px',
                        maxWidth: '75%',
                        fontSize: '12px',
                      }}
                    >
                      <small style={{ display: 'block', fontSize: '10px', opacity: 0.8 }}>{m.senderUsername ? `@${m.senderUsername}` : m.senderName}</small>
                      {m.content}
                    </div>
                  ))}
                </div>
                <form onSubmit={handleSendMsg} style={{ display: 'flex', gap: '8px' }}>
                  <input className="es-input" value={msgText} onChange={(e) => setMsgText(e.target.value)} placeholder="Type a message..." />
                  <button type="submit" className="es-btn es-btn-primary"><Send size={14} /></button>
                </form>
              </>
            ) : (
              <div className="empty-state"><p>Select a conversation or message someone from People.</p></div>
            )}
          </div>
        </div>
      )}

      {tab === 'profile' && viewedProfile && (
        <section className="es-card">
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: '20px', alignItems: 'center', justifyContent: 'space-between', paddingBottom: '18px', borderBottom: '1px solid #E2E8F0' }}>
            <div style={{ display: 'flex', gap: '16px', alignItems: 'center' }}>
              <div style={{ width: '74px', height: '74px', borderRadius: '50%', background: '#0D99FF', color: '#FFFFFF', display: 'grid', placeItems: 'center', fontSize: '28px', fontWeight: 800, border: '3px solid #FFD438', overflow: 'hidden' }}>
                {viewedProfile.profilePhoto ? <img src={viewedProfile.profilePhoto} alt="" style={{ width: '100%', height: '100%', objectFit: 'cover' }} /> : (viewedProfile.name || 'U').charAt(0)}
              </div>
              <div>
                <h2 style={{ margin: 0 }}>{viewedProfile.name} {viewedProfile.username && <span style={{ color: '#0D99FF', fontSize: '15px' }}>@{viewedProfile.username}</span>}</h2>
                <p style={{ margin: '4px 0', fontSize: '12px', color: '#64748B' }}>{viewedProfile.collegeName || 'EventSphere'} · {viewedProfile.department || viewedProfile.role}</p>
                {viewedProfile.bio && <p style={{ margin: '4px 0 0', fontSize: '12px' }}>{viewedProfile.bio}</p>}
              </div>
            </div>
            <div style={{ display: 'flex', gap: '20px', textAlign: 'center', alignItems: 'center' }}>
              <div><strong style={{ fontSize: '18px', display: 'block' }}>{viewedProfile.postsCount ?? (viewedProfile.posts?.length || 0)}</strong><small style={{ color: '#64748B' }}>Posts</small></div>
              <button type="button" onClick={() => void openFollowList('followers', viewedProfile.userId)} style={{ background: 'none', border: 0, padding: 0 }}>
                <strong style={{ fontSize: '18px', display: 'block' }}>{viewedProfile.followersCount || 0}</strong><small style={{ color: '#0877CC' }}>Followers</small>
              </button>
              <button type="button" onClick={() => void openFollowList('following', viewedProfile.userId)} style={{ background: 'none', border: 0, padding: 0 }}>
                <strong style={{ fontSize: '18px', display: 'block' }}>{viewedProfile.followingCount || 0}</strong><small style={{ color: '#0877CC' }}>Following</small>
              </button>
              {viewedProfile.userId === user?.userId && (
                <button
                  type="button"
                  className="es-btn es-btn-outline es-btn-sm"
                  title="Liked posts, saved posts & requests"
                  onClick={() => {
                    setShowProfileMenu((v) => !v);
                    void loadRequestsAndAlerts();
                  }}
                >
                  <MoreVertical size={15} />
                </button>
              )}
            </div>
            {viewedProfile.userId !== user?.userId && (
              <div style={{ display: 'flex', gap: '8px' }}>
                <button type="button" className="es-btn es-btn-primary" onClick={() => handleFollow(viewedProfile)}>
                  {viewedProfile.followStatus === 'ACCEPTED' ? 'Following' : viewedProfile.followStatus === 'PENDING' ? 'Requested' : 'Follow'}
                </button>
                <button type="button" className="es-btn es-btn-yellow" onClick={() => startDirect(viewedProfile.userId)}>
                  Message
                </button>
              </div>
            )}
          </div>

          {showProfileMenu && viewedProfile.userId === user?.userId && (
            <div className="es-card" style={{ marginTop: '14px', background: '#F8FAFC', display: 'grid', gap: '12px' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <strong style={{ fontSize: '14px' }}>Activity, Liked Posts &amp; Requests</strong>
                <button type="button" className="es-btn es-btn-outline es-btn-sm" onClick={() => setShowProfileMenu(false)}><X size={13} /></button>
              </div>
              <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
                <button type="button" className="es-btn es-btn-outline es-btn-sm" onClick={() => { setShowProfileMenu(false); setTab('saved'); }}>
                  <Bookmark size={13} /> Saved Posts
                </button>
                <button type="button" className="es-btn es-btn-outline es-btn-sm" onClick={() => { setShowProfileMenu(false); setTab('requests'); }}>
                  <Bell size={13} /> Follow Requests ({followRequests.length})
                </button>
              </div>
              {posts.filter((p) => p.likedByMe).length > 0 && (
                <div>
                  <strong style={{ fontSize: '12px', color: '#475569' }}>Liked Posts (click to unlike)</strong>
                  <div style={{ display: 'grid', gap: '6px', marginTop: '6px' }}>
                    {posts.filter((p) => p.likedByMe).map((p) => (
                      <div key={`liked-${p.postId}`} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', fontSize: '12px', background: '#FFFFFF', padding: '8px 10px', borderRadius: '8px', border: '1px solid #E2E8F0' }}>
                        <span><b>{p.authorName}:</b> {p.content?.slice(0, 60)}</span>
                        <button type="button" className="es-btn es-btn-outline es-btn-sm" onClick={() => void handleLike(p.postId)}>Unlike</button>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </div>
          )}

          <h3 style={{ margin: '16px 0 12px', display: 'flex', alignItems: 'center', gap: '6px' }}>
            <UserRound size={16} color="#0D99FF" /> Posts ({viewedProfile.posts?.length || 0})
          </h3>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(240px, 1fr))', gap: '12px' }}>
            {(viewedProfile.posts || []).map((p: any, idx: number) => (
              <article key={p.postId} className="es-card" style={{ padding: '14px' }}>
                {p.mediaUrl && p.mediaType !== 'VIDEO' && (
                  <ProgressiveImage
                    src={p.mediaUrl}
                    eager={idx < 3}
                    style={{ width: '100%', maxHeight: '220px', objectFit: 'contain', background: '#F8FAFC', borderRadius: '8px', marginBottom: '8px' }}
                  />
                )}
                <p style={{ margin: 0, fontSize: '12px', lineHeight: 1.5 }}>{p.content}</p>
                <div style={{ fontSize: '11px', color: '#64748B', marginTop: '8px' }}>♥ {p.likeCount || 0} · 💬 {p.commentCount || 0}</div>
              </article>
            ))}
          </div>
        </section>
      )}

      {followListModal && (
        <div className="es-modal-backdrop">
          <div className="es-modal" style={{ maxWidth: '420px' }}>
            <div className="es-modal-head">
              <h2>{followListModal.title}</h2>
              <button type="button" className="es-modal-close" onClick={() => setFollowListModal(null)}><X size={16} /></button>
            </div>
            <div className="es-modal-body" style={{ display: 'grid', gap: '8px', maxHeight: '340px', overflowY: 'auto' }}>
              {followListModal.items.length === 0 ? (
                <p style={{ fontSize: '12px', color: '#64748B', margin: 0 }}>No users to show yet.</p>
              ) : (
                followListModal.items.map((item: any) => (
                  <button
                    key={item.userId}
                    type="button"
                    className="registration-card"
                    style={{ textAlign: 'left', width: '100%' }}
                    onClick={() => {
                      setFollowListModal(null);
                      void openUserProfile(item.userId);
                    }}
                  >
                    <div className="registration-icon">{(item.name || 'U').charAt(0)}</div>
                    <div>
                      <h3>{item.name} {item.username ? <span style={{ color: '#0D99FF' }}>@{item.username}</span> : ''}</h3>
                      <p>{item.collegeName || 'EventSphere'} {item.department ? `· ${item.department}` : ''}</p>
                    </div>
                  </button>
                ))
              )}
            </div>
          </div>
        </div>
      )}
    </main>
  );
}
