import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react';
import {
  Award,
  BarChart2,
  Bell,
  CheckCircle2,
  FileText,
  Lock,
  Megaphone,
  MessageCircle,
  MessageSquare,
  Printer,
  Send,
  ShieldQuestion,
  ThumbsUp,
  Trash2,
  Trophy,
  Upload,
  Users,
} from 'lucide-react';
import {
  collabApi,
  competitionApi,
  profileApi,
  type EventItem,
} from '../api/eventSphereApi';

export type EventHubTab = 'competition' | 'forum' | 'room' | 'polls';

interface EventHubPanelProps {
  event: EventItem;
  user: any;
  isAdminMode?: boolean;
  initialTab?: EventHubTab;
  isRegistered?: boolean;
}

function escapeHtml(text: string): string {
  return text
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

export default function EventHubPanel({
  event,
  user,
  isAdminMode = false,
  initialTab = 'competition',
  isRegistered = false,
}: EventHubPanelProps) {
  const isApprovedAdmin =
    isAdminMode ||
    (user?.role?.toUpperCase() === 'ADMIN' &&
      Boolean(user?.adminScope) &&
      user?.adminScope !== 'NONE');

  const [tab, setTab] = useState<EventHubTab>(initialTab);
  const [loading, setLoading] = useState(true);
  const [notice, setNotice] = useState('');
  const [error, setError] = useState('');

  // Competition state
  const [rounds, setRounds] = useState<any[]>([]);
  const [results, setResults] = useState<any[]>([]);
  const [roundForm, setRoundForm] = useState({
    roundNumber: '1',
    title: '',
    venue: '',
    startTime: '',
    endTime: '',
    status: 'UPCOMING',
    description: '',
  });
  const [resultForm, setResultForm] = useState({
    rankPosition: '1',
    participantName: '',
    teamName: '',
    score: '',
    awardBadge: '1st Place',
    remarks: '',
  });

  // Collab workspace state
  const [workspace, setWorkspace] = useState<any>(null);

  // Forum & Q&A composer
  const [forumKind, setForumKind] = useState<'FORUM' | 'QA' | 'ASK_ORGANIZER'>('FORUM');
  const [forumFilter, setForumFilter] = useState<'ALL' | 'FORUM' | 'QA' | 'ASK_ORGANIZER'>('ALL');
  const [forumTitle, setForumTitle] = useState('');
  const [forumContent, setForumContent] = useState('');
  const [anonymousQa, setAnonymousQa] = useState(false);
  const [replyTargetId, setReplyTargetId] = useState<number | null>(null);
  const [replyText, setReplyText] = useState('');
  const [answerDrafts, setAnswerDrafts] = useState<Record<number, string>>({});

  // Room, Team & Broadcast state
  const [roomMessage, setRoomMessage] = useState('');
  const [teamMessage, setTeamMessage] = useState('');
  const [adminTeamTarget, setAdminTeamTarget] = useState('');
  const [broadcastTitle, setBroadcastTitle] = useState('');
  const [broadcastMessage, setBroadcastMessage] = useState('');

  // Polls & Docs state
  const [pollQuestion, setPollQuestion] = useState('');
  const [pollOptionsText, setPollOptionsText] = useState('Yes, No');
  const [docTitle, setDocTitle] = useState('');
  const [docDescription, setDocDescription] = useState('');
  const [docUrl, setDocUrl] = useState('');
  const [docType, setDocType] = useState('PDF');
  const [uploadingDoc, setUploadingDoc] = useState(false);

  const loadAll = useCallback(async (showSpinner = true) => {
    if (showSpinner) setLoading(true);
    setError('');
    try {
      const [compRes, collabRes] = await Promise.allSettled([
        competitionApi.get(event.eventId),
        user ? collabApi.getWorkspace(event.eventId) : Promise.reject(new Error('GUEST')),
      ]);

      if (compRes.status === 'fulfilled') {
        setRounds(Array.isArray(compRes.value.data?.rounds) ? compRes.value.data.rounds : []);
        setResults(Array.isArray(compRes.value.data?.results) ? compRes.value.data.results : []);
      }

      if (collabRes.status === 'fulfilled') {
        setWorkspace(collabRes.value.data);
      } else {
        setWorkspace(null);
      }
    } catch (err: any) {
      setError(err?.response?.data?.message || 'Unable to load event hub details.');
    } finally {
      setLoading(false);
    }
  }, [event.eventId, user]);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadAll(false);
    }, 0);
    return () => window.clearTimeout(timer);
  }, [loadAll]);

  const posts: any[] = useMemo(
    () => (Array.isArray(workspace?.posts) ? workspace.posts : []),
    [workspace]
  );
  const teamPosts: any[] = useMemo(
    () => (Array.isArray(workspace?.teamPosts) ? workspace.teamPosts : []),
    [workspace]
  );
  const polls: any[] = useMemo(
    () => (Array.isArray(workspace?.polls) ? workspace.polls : []),
    [workspace]
  );
  const documents: any[] = useMemo(
    () => (Array.isArray(workspace?.documents) ? workspace.documents : []),
    [workspace]
  );

  const announcements = useMemo(
    () => posts.filter((p) => p.postKind === 'ANNOUNCEMENT'),
    [posts]
  );
  const roomPosts = useMemo(
    () => posts.filter((p) => p.postKind === 'ROOM').slice().reverse(),
    [posts]
  );
  const forumTopPosts = useMemo(() => {
    return posts.filter((p) => {
      if (!['FORUM', 'QA', 'ASK_ORGANIZER'].includes(p.postKind) || p.parentId) return false;
      return forumFilter === 'ALL' || p.postKind === forumFilter;
    });
  }, [posts, forumFilter]);

  const repliesByParent = useMemo(() => {
    const map: Record<number, any[]> = {};
    for (const p of posts) {
      if (p.parentId) {
        if (!map[p.parentId]) map[p.parentId] = [];
        map[p.parentId].push(p);
      }
    }
    return map;
  }, [posts]);

  const matchedWinner = useMemo(() => {
    const uName = (user?.name || '').trim().toLowerCase();
    const myTeam = (workspace?.myTeamName || '').trim().toLowerCase();
    return results.find(
      (r) =>
        (uName && (r.participantName || '').trim().toLowerCase() === uName) ||
        (myTeam && (r.teamName || '').trim().toLowerCase() === myTeam)
    );
  }, [results, user?.name, workspace?.myTeamName]);

  const handlePrintCertificate = () => {
    const recipient = matchedWinner?.participantName || user?.name || 'Participant';
    const award = matchedWinner?.awardBadge
      ? `${matchedWinner.awardBadge} (Rank #${matchedWinner.rankPosition})`
      : 'Certificate of Participation';
    const teamLine = matchedWinner?.teamName || workspace?.myTeamName;
    const html = `<!doctype html>
<html>
<head>
<meta charset="utf-8" />
<title>Certificate - ${escapeHtml(event.eventName)}</title>
<style>
  body { font-family: Georgia, serif; background: #f8fafc; padding: 32px; color: #0f172a; }
  .cert { max-width: 780px; margin: 0 auto; background: #fff; border: 10px double #0d99ff; padding: 48px; text-align: center; box-shadow: 0 12px 32px rgba(15,23,42,.08); }
  .eyebrow { font-family: sans-serif; letter-spacing: 0.16em; font-size: 12px; color: #0d99ff; font-weight: 700; text-transform: uppercase; }
  h1 { font-size: 36px; margin: 14px 0 8px; }
  .award { display: inline-block; background: #ffd438; padding: 6px 18px; border-radius: 999px; font-family: sans-serif; font-weight: 700; font-size: 14px; margin: 8px 0 22px; }
  .name { font-size: 30px; font-weight: 700; color: #0877cc; border-bottom: 2px solid #cbd5e1; display: inline-block; padding: 4px 28px 8px; margin: 10px 0 16px; }
  .meta { font-family: sans-serif; font-size: 14px; color: #475569; margin-top: 24px; }
  @media print { body { background: #fff; padding: 0; } .no-print { display: none; } }
</style>
</head>
<body>
  <div class="cert">
    <div class="eyebrow">EventSphere Official Recognition</div>
    <h1>${escapeHtml(award)}</h1>
    <div class="award">${escapeHtml(event.categoryName || 'Campus Event')}</div>
    <p>This proudly certifies that</p>
    <div class="name">${escapeHtml(recipient)}</div>
    ${teamLine ? `<p>Representing Team <strong>${escapeHtml(teamLine)}</strong></p>` : ''}
    <p>successfully participated in <strong>${escapeHtml(event.eventName)}</strong> held at ${escapeHtml(event.venue || 'Campus')} on ${escapeHtml(event.eventDate || '')}.</p>
    <div class="meta">Issued via EventSphere Competition &amp; Participation Portal · Organizer: ${escapeHtml(event.approvalCollegeName || event.organizerName || 'EventSphere')}</div>
    <div class="no-print" style="margin-top:28px;"><button onclick="window.print()" style="padding:10px 20px;background:#0d99ff;color:#fff;border:0;border-radius:8px;font-weight:700;cursor:pointer;">Print / Save PDF</button></div>
  </div>
</body>
</html>`;
    const win = window.open('', '_blank', 'width=900,height=700');
    if (win) {
      win.document.open();
      win.document.write(html);
      win.document.close();
    }
  };

  // Competition Admin handlers
  const handleAddRound = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    setNotice('');
    try {
      await competitionApi.addRound(event.eventId, {
        roundNumber: Number(roundForm.roundNumber) || 1,
        title: roundForm.title,
        venue: roundForm.venue || undefined,
        startTime: roundForm.startTime || undefined,
        endTime: roundForm.endTime || undefined,
        status: roundForm.status,
        description: roundForm.description || undefined,
      });
      setRoundForm({
        roundNumber: String(rounds.length + 2),
        title: '',
        venue: '',
        startTime: '',
        endTime: '',
        status: 'UPCOMING',
        description: '',
      });
      setNotice('Competition round added.');
      await loadAll();
    } catch (err: any) {
      setError(err?.response?.data?.message || 'Could not add round.');
    }
  };

  const handleRoundStatus = async (roundId: number, status: string) => {
    setError('');
    try {
      await competitionApi.updateRoundStatus(event.eventId, roundId, status);
      setNotice(`Round status updated to ${status}.`);
      await loadAll();
    } catch (err: any) {
      setError(err?.response?.data?.message || 'Could not update round status.');
    }
  };

  const handleAddResult = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    setNotice('');
    try {
      await competitionApi.addResult(event.eventId, {
        rankPosition: Number(resultForm.rankPosition) || 1,
        participantName: resultForm.participantName,
        teamName: resultForm.teamName || undefined,
        score: resultForm.score || undefined,
        awardBadge: resultForm.awardBadge || 'Winner',
        remarks: resultForm.remarks || undefined,
      });
      setResultForm({
        rankPosition: String(results.length + 2),
        participantName: '',
        teamName: '',
        score: '',
        awardBadge: 'Winner',
        remarks: '',
      });
      setNotice('Result published to leaderboard.');
      await loadAll();
    } catch (err: any) {
      setError(err?.response?.data?.message || 'Could not publish result.');
    }
  };

  // Collab handlers
  const handleForumSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (!forumContent.trim()) return;
    setError('');
    setNotice('');
    try {
      await collabApi.createPost(event.eventId, {
        postKind: forumKind,
        title: forumTitle.trim() || undefined,
        content: forumContent.trim(),
        anonymous: forumKind !== 'ASK_ORGANIZER' && anonymousQa,
      });
      setForumTitle('');
      setForumContent('');
      setAnonymousQa(false);
      setNotice(
        forumKind === 'ASK_ORGANIZER'
          ? 'Question sent to event organizers!'
          : forumKind === 'QA'
            ? 'Live Q&A question posted!'
            : 'Discussion thread posted!'
      );
      await loadAll();
    } catch (err: any) {
      setError(err?.response?.data?.message || 'Could not publish message.');
    }
  };

  const handleReplySubmit = async (parentId: number, postKind: string) => {
    if (!replyText.trim()) return;
    setError('');
    try {
      await collabApi.createPost(event.eventId, {
        postKind,
        content: replyText.trim(),
        parentId,
      });
      setReplyTargetId(null);
      setReplyText('');
      await loadAll();
    } catch (err: any) {
      setError(err?.response?.data?.message || 'Could not send reply.');
    }
  };

  const handleRoomSend = async (e: FormEvent) => {
    e.preventDefault();
    if (!roomMessage.trim()) return;
    setError('');
    try {
      await collabApi.createPost(event.eventId, {
        postKind: 'ROOM',
        content: roomMessage.trim(),
      });
      setRoomMessage('');
      await loadAll();
    } catch (err: any) {
      setError(err?.response?.data?.message || 'Could not post to room.');
    }
  };

  const handleTeamSend = async (e: FormEvent) => {
    e.preventDefault();
    if (!teamMessage.trim()) return;
    setError('');
    try {
      await collabApi.createPost(event.eventId, {
        postKind: 'TEAM',
        content: teamMessage.trim(),
        teamName: isApprovedAdmin ? adminTeamTarget.trim() || undefined : undefined,
      });
      setTeamMessage('');
      await loadAll();
    } catch (err: any) {
      setError(err?.response?.data?.message || 'Could not post to private team space.');
    }
  };

  const handleBroadcast = async (e: FormEvent) => {
    e.preventDefault();
    if (!broadcastMessage.trim()) return;
    setError('');
    setNotice('');
    try {
      const { data } = await collabApi.broadcast(
        event.eventId,
        broadcastTitle.trim() || 'Organizer Broadcast',
        broadcastMessage.trim()
      );
      setBroadcastTitle('');
      setBroadcastMessage('');
      setNotice(`Broadcast pinned & delivered to ${data?.notifiedParticipants ?? 0} participant(s).`);
      await loadAll();
    } catch (err: any) {
      setError(err?.response?.data?.message || 'Broadcast failed.');
    }
  };

  const handleSendTeamReminders = async () => {
    setError('');
    setNotice('');
    try {
      const { data } = await collabApi.sendTeamReminders(event.eventId);
      setNotice(`Team & participant reminders queued (${data?.remindedCount ?? 0} sent).`);
    } catch (err: any) {
      setError(err?.response?.data?.message || 'Could not trigger reminders.');
    }
  };

  const handleCreatePoll = async (e: FormEvent) => {
    e.preventDefault();
    const options = pollOptionsText
      .split(',')
      .map((s) => s.trim())
      .filter(Boolean);
    if (!pollQuestion.trim() || options.length < 2) {
      setError('Enter a poll question and at least 2 comma-separated options.');
      return;
    }
    setError('');
    setNotice('');
    try {
      await collabApi.createPoll(event.eventId, pollQuestion.trim(), options);
      setPollQuestion('');
      setPollOptionsText('Yes, No');
      setNotice('Poll launched!');
      await loadAll();
    } catch (err: any) {
      setError(err?.response?.data?.message || 'Could not create poll.');
    }
  };

  const handleDocUploadFile = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setUploadingDoc(true);
    setError('');
    try {
      const { data } = await profileApi.uploadMedia(file);
      const uploadedUrl = data?.secureUrl || data?.url || '';
      if (uploadedUrl) {
        setDocUrl(uploadedUrl);
        if (!docTitle.trim()) setDocTitle(file.name);
        setNotice('File uploaded. Review title and click Share Document.');
      }
    } catch (err: any) {
      setError(err?.response?.data?.message || 'Upload failed — paste a public https:// document link instead.');
    } finally {
      setUploadingDoc(false);
    }
  };

  const handleAddDocument = async (e: FormEvent) => {
    e.preventDefault();
    if (!docTitle.trim() || !docUrl.trim()) return;
    setError('');
    setNotice('');
    try {
      await collabApi.addDocument(event.eventId, {
        title: docTitle.trim(),
        description: docDescription.trim() || undefined,
        fileUrl: docUrl.trim(),
        fileType: docType,
      });
      setDocTitle('');
      setDocDescription('');
      setDocUrl('');
      setNotice('Document shared with event members.');
      await loadAll();
    } catch (err: any) {
      setError(err?.response?.data?.message || 'Could not share document.');
    }
  };

  const handleJoinCommunityGroup = async () => {
    setError('');
    setNotice('');
    try {
      const { data } = await collabApi.joinCommunityGroup(event.eventId);
      setNotice(`Joined "${data?.title}" (${data?.memberCount || 1} members). Open Social Hub -> Messages to chat!`);
      await loadAll();
    } catch (err: any) {
      setError(err?.response?.data?.message || 'Could not join post-event community group.');
    }
  };

  return (
    <div style={{ display: 'grid', gap: '14px' }}>
      <div className="es-tabs" style={{ marginTop: 0 }}>
        {([
          ['competition', 'Competition & Cert', rounds.length + results.length],
          ['forum', 'Forum, Q&A & Organizer', forumTopPosts.length],
          ['room', 'Room, Team & Broadcast', announcements.length + roomPosts.length + teamPosts.length],
          ['polls', 'Polls, Docs & Group', polls.length + documents.length],
        ] as const).map(([id, label, count]) => (
          <button
            key={id}
            type="button"
            className={`es-tab ${tab === id ? 'active' : ''}`}
            onClick={() => setTab(id)}
          >
            {label} {count > 0 && <span className="es-tab-badge">{count}</span>}
          </button>
        ))}
      </div>

      {notice && <div className="es-notice es-notice-success" style={{ marginBottom: 0 }}>{notice}</div>}
      {error && <div className="es-notice es-notice-error" style={{ marginBottom: 0 }}>{error}</div>}

      {loading && (
        <div className="es-card" style={{ textAlign: 'center', color: '#64748B', fontSize: '13px' }}>
          Loading competition schedule, Q&amp;A, and collaboration hub...
        </div>
      )}

      {!loading && tab === 'competition' && (
        <div style={{ display: 'grid', gap: '16px' }}>
          {(isRegistered || matchedWinner || isApprovedAdmin) && (
            <div
              className="es-card"
              style={{
                display: 'flex',
                flexWrap: 'wrap',
                gap: '12px',
                alignItems: 'center',
                justifyContent: 'space-between',
                background: 'linear-gradient(135deg, #F0F9FF 0%, #FFFBEB 100%)',
                borderColor: '#BFE5FF',
              }}
            >
              <div style={{ display: 'flex', gap: '10px', alignItems: 'center' }}>
                <Award size={22} color="#0D99FF" />
                <div>
                  <strong style={{ fontSize: '14px', display: 'block' }}>
                    {matchedWinner
                      ? `Winner Recognition: ${matchedWinner.awardBadge || `Rank #${matchedWinner.rankPosition}`}`
                      : 'Participation Certificate Ready'}
                  </strong>
                  <span style={{ fontSize: '12px', color: '#475569' }}>
                    Download or print your verified certificate for {event.eventName}.
                  </span>
                </div>
              </div>
              <button type="button" className="es-btn es-btn-primary es-btn-sm" onClick={handlePrintCertificate}>
                <Printer size={14} /> Print / Save Certificate
              </button>
            </div>
          )}

          <div className="es-card">
            <h3 style={{ margin: '0 0 12px', display: 'flex', alignItems: 'center', gap: '8px', fontSize: '15px' }}>
              <Trophy size={16} color="#0D99FF" /> Rounds &amp; Competition Schedule ({rounds.length})
            </h3>
            {rounds.length === 0 ? (
              <p style={{ margin: 0, fontSize: '12px', color: '#64748B' }}>
                No competition rounds have been scheduled yet.
              </p>
            ) : (
              <div style={{ display: 'grid', gap: '10px' }}>
                {rounds.map((r) => (
                  <div
                    key={r.id}
                    style={{
                      border: '1px solid #E2E8F0',
                      borderRadius: '10px',
                      padding: '12px',
                      display: 'flex',
                      flexWrap: 'wrap',
                      justifyContent: 'space-between',
                      gap: '10px',
                      alignItems: 'center',
                    }}
                  >
                    <div>
                      <div style={{ display: 'flex', alignItems: 'center', gap: '8px', flexWrap: 'wrap' }}>
                        <span className="es-pill-blue">Round {r.roundNumber}</span>
                        <strong style={{ fontSize: '14px' }}>{r.title}</strong>
                        <span
                          className="es-pill-blue"
                          style={{
                            background: r.status === 'LIVE' ? '#DCFCE7' : r.status === 'COMPLETED' ? '#E2E8F0' : '#FEF3C7',
                            color: r.status === 'LIVE' ? '#166534' : r.status === 'COMPLETED' ? '#334155' : '#92400E',
                          }}
                        >
                          {r.status}
                        </span>
                      </div>
                      {r.description && <p style={{ margin: '6px 0 0', fontSize: '12px', color: '#475569' }}>{r.description}</p>}
                      <div style={{ marginTop: '4px', fontSize: '11px', color: '#64748B' }}>
                        {r.venue ? `Venue: ${r.venue}` : ''}
                        {r.startTime ? ` · ${r.startTime}${r.endTime ? ` - ${r.endTime}` : ''}` : ''}
                      </div>
                    </div>
                    {isApprovedAdmin && (
                      <div style={{ display: 'flex', gap: '6px', alignItems: 'center' }}>
                        <select
                          className="es-input"
                          style={{ width: '130px', padding: '6px 8px', fontSize: '12px' }}
                          value={r.status}
                          onChange={(e) => void handleRoundStatus(r.id, e.target.value)}
                        >
                          <option value="UPCOMING">UPCOMING</option>
                          <option value="LIVE">LIVE</option>
                          <option value="COMPLETED">COMPLETED</option>
                        </select>
                        <button
                          type="button"
                          className="es-btn es-btn-danger es-btn-sm"
                          onClick={() => void competitionApi.deleteRound(event.eventId, r.id).then(() => loadAll())}
                        >
                          <Trash2 size={13} />
                        </button>
                      </div>
                    )}
                  </div>
                ))}
              </div>
            )}

            {isApprovedAdmin && (
              <form
                onSubmit={handleAddRound}
                style={{ marginTop: '14px', paddingTop: '14px', borderTop: '1px solid #E2E8F0', display: 'grid', gap: '8px' }}
              >
                <strong style={{ fontSize: '13px' }}>Add Competition Round</strong>
                <div style={{ display: 'grid', gridTemplateColumns: '80px 1fr 1fr', gap: '8px' }}>
                  <input
                    className="es-input"
                    type="number"
                    min={1}
                    placeholder="#"
                    value={roundForm.roundNumber}
                    onChange={(e) => setRoundForm({ ...roundForm, roundNumber: e.target.value })}
                  />
                  <input
                    className="es-input"
                    placeholder="Round title (e.g. Qualifier Quiz)"
                    value={roundForm.title}
                    onChange={(e) => setRoundForm({ ...roundForm, title: e.target.value })}
                    required
                  />
                  <input
                    className="es-input"
                    placeholder="Venue / Room"
                    value={roundForm.venue}
                    onChange={(e) => setRoundForm({ ...roundForm, venue: e.target.value })}
                  />
                </div>
                <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr 130px', gap: '8px' }}>
                  <input
                    className="es-input"
                    placeholder="Start (e.g. 10:00 AM)"
                    value={roundForm.startTime}
                    onChange={(e) => setRoundForm({ ...roundForm, startTime: e.target.value })}
                  />
                  <input
                    className="es-input"
                    placeholder="End (e.g. 12:30 PM)"
                    value={roundForm.endTime}
                    onChange={(e) => setRoundForm({ ...roundForm, endTime: e.target.value })}
                  />
                  <select
                    className="es-input"
                    value={roundForm.status}
                    onChange={(e) => setRoundForm({ ...roundForm, status: e.target.value })}
                  >
                    <option value="UPCOMING">UPCOMING</option>
                    <option value="LIVE">LIVE</option>
                    <option value="COMPLETED">COMPLETED</option>
                  </select>
                </div>
                <div style={{ display: 'flex', gap: '8px' }}>
                  <input
                    className="es-input"
                    placeholder="Short instructions or rules"
                    value={roundForm.description}
                    onChange={(e) => setRoundForm({ ...roundForm, description: e.target.value })}
                  />
                  <button type="submit" className="es-btn es-btn-primary es-btn-sm">
                    Add Round
                  </button>
                </div>
              </form>
            )}
          </div>

          <div className="es-card">
            <h3 style={{ margin: '0 0 12px', display: 'flex', alignItems: 'center', gap: '8px', fontSize: '15px' }}>
              <Award size={16} color="#D97706" /> Leaderboard &amp; Winners ({results.length})
            </h3>
            {results.length === 0 ? (
              <p style={{ margin: 0, fontSize: '12px', color: '#64748B' }}>
                Leaderboard results will appear here once evaluated by organizers.
              </p>
            ) : (
              <div style={{ display: 'grid', gap: '8px' }}>
                {results.map((r) => (
                  <div
                    key={r.id}
                    style={{
                      display: 'flex',
                      flexWrap: 'wrap',
                      justifyContent: 'space-between',
                      alignItems: 'center',
                      gap: '8px',
                      padding: '10px 12px',
                      border: '1px solid #E2E8F0',
                      borderRadius: '10px',
                      background: r.rankPosition === 1 ? '#FFFBEB' : '#FFFFFF',
                    }}
                  >
                    <div>
                      <strong>#{r.rankPosition} {r.participantName}</strong>
                      {r.teamName && <span style={{ color: '#0877CC', fontSize: '12px', marginLeft: '6px' }}>({r.teamName})</span>}
                      {r.remarks && <div style={{ fontSize: '11px', color: '#64748B' }}>{r.remarks}</div>}
                    </div>
                    <div style={{ display: 'flex', gap: '8px', alignItems: 'center' }}>
                      {r.score && <span className="es-pill-blue">{r.score}</span>}
                      <span className="es-pill-blue" style={{ background: '#FEF3C7', color: '#92400E' }}>
                        {r.awardBadge || 'Winner'}
                      </span>
                      {isApprovedAdmin && (
                        <button
                          type="button"
                          className="es-btn es-btn-danger es-btn-sm"
                          onClick={() => void competitionApi.deleteResult(event.eventId, r.id).then(() => loadAll())}
                        >
                          <Trash2 size={13} />
                        </button>
                      )}
                    </div>
                  </div>
                ))}
              </div>
            )}

            {isApprovedAdmin && (
              <form
                onSubmit={handleAddResult}
                style={{ marginTop: '14px', paddingTop: '14px', borderTop: '1px solid #E2E8F0', display: 'grid', gap: '8px' }}
              >
                <strong style={{ fontSize: '13px' }}>Publish Winner / Score</strong>
                <div style={{ display: 'grid', gridTemplateColumns: '75px 1fr 1fr', gap: '8px' }}>
                  <input
                    className="es-input"
                    type="number"
                    min={1}
                    placeholder="Rank"
                    value={resultForm.rankPosition}
                    onChange={(e) => setResultForm({ ...resultForm, rankPosition: e.target.value })}
                  />
                  <input
                    className="es-input"
                    placeholder="Participant name"
                    value={resultForm.participantName}
                    onChange={(e) => setResultForm({ ...resultForm, participantName: e.target.value })}
                    required
                  />
                  <input
                    className="es-input"
                    placeholder="Team name (optional)"
                    value={resultForm.teamName}
                    onChange={(e) => setResultForm({ ...resultForm, teamName: e.target.value })}
                  />
                </div>
                <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr 1fr auto', gap: '8px' }}>
                  <input
                    className="es-input"
                    placeholder="Score (e.g. 96/100)"
                    value={resultForm.score}
                    onChange={(e) => setResultForm({ ...resultForm, score: e.target.value })}
                  />
                  <input
                    className="es-input"
                    placeholder="Badge (e.g. 1st Place)"
                    value={resultForm.awardBadge}
                    onChange={(e) => setResultForm({ ...resultForm, awardBadge: e.target.value })}
                  />
                  <input
                    className="es-input"
                    placeholder="Remarks"
                    value={resultForm.remarks}
                    onChange={(e) => setResultForm({ ...resultForm, remarks: e.target.value })}
                  />
                  <button type="submit" className="es-btn es-btn-primary es-btn-sm">
                    Add
                  </button>
                </div>
              </form>
            )}
          </div>
        </div>
      )}

      {!loading && tab === 'forum' && (
        <div style={{ display: 'grid', gap: '14px' }}>
          {!workspace ? (
            <div className="es-card" style={{ fontSize: '13px', color: '#64748B' }}>
              Sign in as an approved student or admin to participate in the event discussion forum, anonymous Q&amp;A, and Ask the Organizer.
            </div>
          ) : (
            <>
              <form className="es-card" onSubmit={handleForumSubmit} style={{ display: 'grid', gap: '10px' }}>
                <div className="es-chip-row">
                  {([
                    ['FORUM', 'Discussion Forum'],
                    ['QA', 'Live Q&A'],
                    ['ASK_ORGANIZER', 'Ask the Organizer'],
                  ] as const).map(([kind, label]) => (
                    <button
                      key={kind}
                      type="button"
                      className={`filter-chip ${forumKind === kind ? 'active' : ''}`}
                      onClick={() => setForumKind(kind)}
                    >
                      {label}
                    </button>
                  ))}
                </div>
                {forumKind === 'FORUM' && (
                  <input
                    className="es-input"
                    placeholder="Topic title (optional)"
                    value={forumTitle}
                    onChange={(e) => setForumTitle(e.target.value)}
                  />
                )}
                <textarea
                  className="es-textarea"
                  rows={2}
                  placeholder={
                    forumKind === 'ASK_ORGANIZER'
                      ? 'Send a direct question to the event organizers...'
                      : forumKind === 'QA'
                        ? 'Ask a live Q&A question (participants can upvote)...'
                        : 'Start a discussion about rules, team finding, or prep...'
                  }
                  value={forumContent}
                  onChange={(e) => setForumContent(e.target.value)}
                  required
                />
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '8px' }}>
                  {forumKind !== 'ASK_ORGANIZER' ? (
                    <label style={{ display: 'flex', alignItems: 'center', gap: '6px', fontSize: '12px', color: '#475569' }}>
                      <input
                        type="checkbox"
                        checked={anonymousQa}
                        onChange={(e) => setAnonymousQa(e.target.checked)}
                      />
                      Post anonymously
                    </label>
                  ) : (
                    <span style={{ fontSize: '12px', color: '#64748B' }}>
                      Notifies the event organizer immediately.
                    </span>
                  )}
                  <button type="submit" className="es-btn es-btn-primary es-btn-sm">
                    <Send size={13} /> Post
                  </button>
                </div>
              </form>

              <div className="es-chip-row">
                {([
                  ['ALL', 'All Threads'],
                  ['FORUM', 'Forum'],
                  ['QA', 'Live Q&A'],
                  ['ASK_ORGANIZER', 'Organizer Questions'],
                ] as const).map(([f, label]) => (
                  <button
                    key={f}
                    type="button"
                    className={`filter-chip ${forumFilter === f ? 'active' : ''}`}
                    onClick={() => setForumFilter(f)}
                  >
                    {label}
                  </button>
                ))}
              </div>

              {forumTopPosts.length === 0 ? (
                <div className="es-card" style={{ fontSize: '12px', color: '#64748B' }}>
                  No questions or discussions yet. Start the first thread above!
                </div>
              ) : (
                forumTopPosts.map((p) => (
                  <article key={p.id} className="es-card" style={{ display: 'grid', gap: '8px' }}>
                    <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '6px' }}>
                      <div style={{ display: 'flex', alignItems: 'center', gap: '8px', flexWrap: 'wrap' }}>
                        <span className="es-pill-blue">
                          {p.postKind === 'ASK_ORGANIZER' ? 'Organizer Q' : p.postKind === 'QA' ? 'Live Q&A' : 'Forum'}
                        </span>
                        <strong style={{ fontSize: '13px' }}>{p.authorName}</strong>
                        {p.answered && (
                          <span className="es-pill-blue" style={{ background: '#DCFCE7', color: '#166534' }}>
                            <CheckCircle2 size={11} /> Answered
                          </span>
                        )}
                      </div>
                      <div style={{ display: 'flex', gap: '6px' }}>
                        <button
                          type="button"
                          className="es-btn es-btn-outline es-btn-sm"
                          onClick={() => void collabApi.upvote(event.eventId, p.id).then(() => loadAll())}
                        >
                          <ThumbsUp size={12} /> {p.upvotes || 0}
                        </button>
                        <button
                          type="button"
                          className="es-btn es-btn-outline es-btn-sm"
                          onClick={() => setReplyTargetId(replyTargetId === p.id ? null : p.id)}
                        >
                          <MessageSquare size={12} /> Reply
                        </button>
                      </div>
                    </div>
                    {p.title && <strong style={{ fontSize: '14px' }}>{p.title}</strong>}
                    <p style={{ margin: 0, fontSize: '13px', lineHeight: 1.5, whiteSpace: 'pre-wrap' }}>{p.content}</p>

                    {(repliesByParent[p.id] || []).map((rep) => (
                      <div
                        key={rep.id}
                        style={{
                          marginLeft: '16px',
                          padding: '8px 12px',
                          background: '#F8FAFC',
                          borderLeft: '3px solid #0D99FF',
                          borderRadius: '6px',
                          fontSize: '12px',
                        }}
                      >
                        <strong>{rep.authorName}:</strong> {rep.content}
                      </div>
                    ))}

                    {replyTargetId === p.id && (
                      <div style={{ display: 'flex', gap: '8px', marginTop: '4px' }}>
                        <input
                          className="es-input"
                          placeholder="Write a reply..."
                          value={replyText}
                          onChange={(e) => setReplyText(e.target.value)}
                        />
                        <button
                          type="button"
                          className="es-btn es-btn-primary es-btn-sm"
                          onClick={() => void handleReplySubmit(p.id, p.postKind)}
                        >
                          Send
                        </button>
                      </div>
                    )}

                    {isApprovedAdmin && !p.answered && (
                      <div style={{ display: 'flex', gap: '8px', paddingTop: '6px', borderTop: '1px dashed #E2E8F0' }}>
                        <input
                          className="es-input"
                          placeholder="Official organizer answer (optional)..."
                          value={answerDrafts[p.id] || ''}
                          onChange={(e) => setAnswerDrafts({ ...answerDrafts, [p.id]: e.target.value })}
                        />
                        <button
                          type="button"
                          className="es-btn es-btn-yellow es-btn-sm"
                          onClick={() =>
                            void collabApi.answer(event.eventId, p.id, answerDrafts[p.id] || undefined).then(() => {
                              setAnswerDrafts({ ...answerDrafts, [p.id]: '' });
                              void loadAll();
                            })
                          }
                        >
                          <ShieldQuestion size={13} /> Mark Answered
                        </button>
                      </div>
                    )}
                  </article>
                ))
              )}
            </>
          )}
        </div>
      )}

      {!loading && tab === 'room' && (
        <div style={{ display: 'grid', gap: '14px' }}>
          {!workspace ? (
            <div className="es-card" style={{ fontSize: '13px', color: '#64748B' }}>
              Sign in to view official announcements, the public event room, and your private team space.
            </div>
          ) : (
            <>
              <div className="es-card" style={{ background: '#FFFBEB', borderColor: '#FDE68A' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '8px', flexWrap: 'wrap', marginBottom: '10px' }}>
                  <h3 style={{ margin: 0, display: 'flex', alignItems: 'center', gap: '8px', fontSize: '15px' }}>
                    <Megaphone size={16} color="#D97706" /> Official Announcement Board ({announcements.length})
                  </h3>
                  {isApprovedAdmin && (
                    <button type="button" className="es-btn es-btn-outline es-btn-sm" onClick={() => void handleSendTeamReminders()}>
                      <Bell size={13} /> Send Team Reminders
                    </button>
                  )}
                </div>
                {announcements.length === 0 ? (
                  <p style={{ margin: 0, fontSize: '12px', color: '#78350F' }}>No organizer announcements yet.</p>
                ) : (
                  <div style={{ display: 'grid', gap: '8px' }}>
                    {announcements.map((a) => (
                      <div key={a.id} style={{ background: '#FFFFFF', padding: '10px 12px', borderRadius: '8px', border: '1px solid #FDE68A' }}>
                        <strong style={{ fontSize: '13px', display: 'block' }}>{a.title || 'Organizer Update'}</strong>
                        <p style={{ margin: '4px 0 0', fontSize: '12px', color: '#334155' }}>{a.content}</p>
                      </div>
                    ))}
                  </div>
                )}

                {isApprovedAdmin && (
                  <form onSubmit={handleBroadcast} style={{ marginTop: '12px', paddingTop: '12px', borderTop: '1px solid #FDE68A', display: 'grid', gap: '8px' }}>
                    <strong style={{ fontSize: '12px' }}>Admin-to-Participant Broadcast</strong>
                    <input
                      className="es-input"
                      placeholder="Announcement title"
                      value={broadcastTitle}
                      onChange={(e) => setBroadcastTitle(e.target.value)}
                    />
                    <div style={{ display: 'flex', gap: '8px' }}>
                      <input
                        className="es-input"
                        placeholder="Message to pin & send to all registered participants..."
                        value={broadcastMessage}
                        onChange={(e) => setBroadcastMessage(e.target.value)}
                        required
                      />
                      <button type="submit" className="es-btn es-btn-primary es-btn-sm">
                        Broadcast
                      </button>
                    </div>
                  </form>
                )}
              </div>

              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(260px, 1fr))', gap: '14px' }}>
                <section className="es-card" style={{ display: 'grid', gap: '10px' }}>
                  <h3 style={{ margin: 0, display: 'flex', alignItems: 'center', gap: '8px', fontSize: '14px' }}>
                    <MessageCircle size={15} color="#0D99FF" /> Public Event Discussion Room
                  </h3>
                  <div style={{ maxHeight: '220px', overflowY: 'auto', display: 'grid', gap: '6px', background: '#F8FAFC', padding: '10px', borderRadius: '8px' }}>
                    {roomPosts.length === 0 ? (
                      <span style={{ fontSize: '12px', color: '#64748B' }}>Say hi in the public room!</span>
                    ) : (
                      roomPosts.map((m) => (
                        <div key={m.id} style={{ fontSize: '12px' }}>
                          <strong style={{ color: '#0877CC' }}>{m.authorName}:</strong> {m.content}
                        </div>
                      ))
                    )}
                  </div>
                  <form onSubmit={handleRoomSend} style={{ display: 'flex', gap: '6px' }}>
                    <input
                      className="es-input"
                      placeholder="Chat in public event room..."
                      value={roomMessage}
                      onChange={(e) => setRoomMessage(e.target.value)}
                    />
                    <button type="submit" className="es-btn es-btn-primary es-btn-sm">
                      <Send size={13} />
                    </button>
                  </form>
                </section>

                <section className="es-card" style={{ display: 'grid', gap: '10px' }}>
                  <h3 style={{ margin: 0, display: 'flex', alignItems: 'center', gap: '8px', fontSize: '14px' }}>
                    <Lock size={15} color="#0D99FF" /> Private Team Collaboration Space
                  </h3>
                  {workspace.myTeamName || isApprovedAdmin ? (
                    <>
                      <div style={{ fontSize: '11px', color: '#475569' }}>
                        {workspace.myTeamName ? (
                          <>
                            Team: <strong>{workspace.myTeamName}</strong>
                            {workspace.myTeamMembers ? ` · Members: ${workspace.myTeamMembers}` : ''}
                          </>
                        ) : (
                          'Admin view — post to any team channel or Admin Team.'
                        )}
                      </div>
                      <div style={{ maxHeight: '200px', overflowY: 'auto', display: 'grid', gap: '6px', background: '#F3FAFF', padding: '10px', borderRadius: '8px' }}>
                        {teamPosts.length === 0 ? (
                          <span style={{ fontSize: '12px', color: '#64748B' }}>No team notes yet.</span>
                        ) : (
                          teamPosts.map((m) => (
                            <div key={m.id} style={{ fontSize: '12px' }}>
                              <strong style={{ color: '#0877CC' }}>
                                [{m.teamName || 'Team'}] {m.authorName}:
                              </strong>{' '}
                              {m.content}
                            </div>
                          ))
                        )}
                      </div>
                      <form onSubmit={handleTeamSend} style={{ display: 'grid', gap: '6px' }}>
                        {isApprovedAdmin && (
                          <input
                            className="es-input"
                            placeholder="Target team name (optional, defaults to Admin Team)"
                            value={adminTeamTarget}
                            onChange={(e) => setAdminTeamTarget(e.target.value)}
                          />
                        )}
                        <div style={{ display: 'flex', gap: '6px' }}>
                          <input
                            className="es-input"
                            placeholder="Share strategy or files with your team..."
                            value={teamMessage}
                            onChange={(e) => setTeamMessage(e.target.value)}
                          />
                          <button type="submit" className="es-btn es-btn-primary es-btn-sm">
                            <Send size={13} />
                          </button>
                        </div>
                      </form>
                    </>
                  ) : (
                    <p style={{ margin: 0, fontSize: '12px', color: '#64748B' }}>
                      Register as a Team for this event to unlock your private team collaboration room.
                    </p>
                  )}
                </section>
              </div>
            </>
          )}
        </div>
      )}

      {!loading && tab === 'polls' && (
        <div style={{ display: 'grid', gap: '14px' }}>
          {!workspace ? (
            <div className="es-card" style={{ fontSize: '13px', color: '#64748B' }}>
              Sign in to vote in event polls, download event documents, and join the post-event community group.
            </div>
          ) : (
            <>
              {/* Post-event community group */}
              <div className="es-card" style={{ display: 'flex', flexWrap: 'wrap', justifyContent: 'space-between', alignItems: 'center', gap: '10px', background: '#F3FAFF', borderColor: '#BFE5FF' }}>
                <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
                  <Users size={20} color="#0D99FF" />
                  <div>
                    <strong style={{ fontSize: '14px', display: 'block' }}>
                      {workspace.communityGroup?.title || `${event.eventName} Community Group`}
                    </strong>
                    <span style={{ fontSize: '12px', color: '#475569' }}>
                      {workspace.communityGroup
                        ? `${workspace.communityGroup.memberCount || 0} member(s) connected after this event`
                        : 'Create or join the post-event community group to stay in touch with peers.'}
                    </span>
                  </div>
                </div>
                <button
                  type="button"
                  className={`es-btn es-btn-sm ${workspace.communityGroup?.joined ? 'es-btn-outline' : 'es-btn-primary'}`}
                  onClick={() => void handleJoinCommunityGroup()}
                >
                  {workspace.communityGroup?.joined ? 'Joined (Sync)' : 'Join Community Group'}
                </button>
              </div>

              {/* Polls & voting */}
              <section className="es-card" style={{ display: 'grid', gap: '12px' }}>
                <h3 style={{ margin: 0, display: 'flex', alignItems: 'center', gap: '8px', fontSize: '15px' }}>
                  <BarChart2 size={16} color="#0D99FF" /> Polls &amp; Voting ({polls.length})
                </h3>
                {polls.length === 0 ? (
                  <p style={{ margin: 0, fontSize: '12px', color: '#64748B' }}>No polls active for this event yet.</p>
                ) : (
                  polls.map((poll) => (
                    <div key={poll.id} style={{ border: '1px solid #E2E8F0', borderRadius: '10px', padding: '12px', display: 'grid', gap: '8px' }}>
                      <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '13px' }}>
                        <strong>{poll.question}</strong>
                        <span style={{ color: '#64748B', fontSize: '12px' }}>{poll.totalVotes || 0} vote(s)</span>
                      </div>
                      {(poll.options || []).map((opt: any) => {
                        const selected = poll.myVoteIndex === opt.index;
                        return (
                          <button
                            key={opt.index}
                            type="button"
                            onClick={() => void collabApi.votePoll(event.eventId, poll.id, opt.index).then(() => loadAll())}
                            style={{
                              position: 'relative',
                              overflow: 'hidden',
                              textAlign: 'left',
                              padding: '8px 12px',
                              borderRadius: '8px',
                              border: selected ? '1px solid #0D99FF' : '1px solid #E2E8F0',
                              background: '#FFFFFF',
                              display: 'flex',
                              justifyContent: 'space-between',
                              alignItems: 'center',
                              fontSize: '12px',
                              fontWeight: selected ? 700 : 500,
                            }}
                          >
                            <span
                              style={{
                                position: 'absolute',
                                inset: 0,
                                width: `${opt.percent || 0}%`,
                                background: selected ? 'rgba(13, 153, 255, 0.14)' : 'rgba(148, 163, 184, 0.14)',
                                pointerEvents: 'none',
                              }}
                            />
                            <span style={{ position: 'relative' }}>{opt.label}</span>
                            <span style={{ position: 'relative', color: '#475569' }}>
                              {opt.percent || 0}% ({opt.votes || 0})
                            </span>
                          </button>
                        );
                      })}
                    </div>
                  ))
                )}

                {isApprovedAdmin && (
                  <form onSubmit={handleCreatePoll} style={{ paddingTop: '10px', borderTop: '1px solid #E2E8F0', display: 'grid', gap: '8px' }}>
                    <strong style={{ fontSize: '12px' }}>Create Poll</strong>
                    <input
                      className="es-input"
                      placeholder="Poll question..."
                      value={pollQuestion}
                      onChange={(e) => setPollQuestion(e.target.value)}
                    />
                    <div style={{ display: 'flex', gap: '8px' }}>
                      <input
                        className="es-input"
                        placeholder="Comma-separated options (e.g. Option A, Option B, Option C)"
                        value={pollOptionsText}
                        onChange={(e) => setPollOptionsText(e.target.value)}
                      />
                      <button type="submit" className="es-btn es-btn-primary es-btn-sm">Launch</button>
                    </div>
                  </form>
                )}
              </section>

              {/* Document sharing */}
              <section className="es-card" style={{ display: 'grid', gap: '10px' }}>
                <h3 style={{ margin: 0, display: 'flex', alignItems: 'center', gap: '8px', fontSize: '15px' }}>
                  <FileText size={16} color="#0D99FF" /> Event Documents &amp; Resources ({documents.length})
                </h3>
                {documents.length === 0 ? (
                  <p style={{ margin: 0, fontSize: '12px', color: '#64748B' }}>No documents shared yet.</p>
                ) : (
                  <div style={{ display: 'grid', gap: '8px' }}>
                    {documents.map((doc) => (
                      <div key={doc.id} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '10px', padding: '10px 12px', border: '1px solid #E2E8F0', borderRadius: '10px' }}>
                        <div>
                          <div style={{ display: 'flex', alignItems: 'center', gap: '6px' }}>
                            <span className="es-pill-blue">{doc.fileType || 'LINK'}</span>
                            <a href={doc.fileUrl} target="_blank" rel="noreferrer" style={{ fontWeight: 700, fontSize: '13px', color: '#0877CC' }}>
                              {doc.title}
                            </a>
                          </div>
                          <div style={{ fontSize: '11px', color: '#64748B', marginTop: '2px' }}>
                            Shared by {doc.uploadedByName} {doc.description ? `· ${doc.description}` : ''}
                          </div>
                        </div>
                        {(isApprovedAdmin || doc.uploadedByName === user?.name) && (
                          <button
                            type="button"
                            className="es-btn es-btn-danger es-btn-sm"
                            onClick={() => void collabApi.deleteDocument(event.eventId, doc.id).then(() => loadAll())}
                          >
                            <Trash2 size={13} />
                          </button>
                        )}
                      </div>
                    ))}
                  </div>
                )}

                {(isApprovedAdmin || isRegistered) && (
                  <form onSubmit={handleAddDocument} style={{ paddingTop: '10px', borderTop: '1px solid #E2E8F0', display: 'grid', gap: '8px' }}>
                    <strong style={{ fontSize: '12px' }}>Share Rulebook, Slides, or File</strong>
                    <div style={{ display: 'grid', gridTemplateColumns: '1fr 110px', gap: '8px' }}>
                      <input
                        className="es-input"
                        placeholder="Document title"
                        value={docTitle}
                        onChange={(e) => setDocTitle(e.target.value)}
                        required
                      />
                      <select className="es-input" value={docType} onChange={(e) => setDocType(e.target.value)}>
                        <option value="PDF">PDF</option>
                        <option value="SLIDES">SLIDES</option>
                        <option value="GUIDE">GUIDE</option>
                        <option value="LINK">LINK</option>
                      </select>
                    </div>
                    <input
                      className="es-input"
                      placeholder="Short note (optional)"
                      value={docDescription}
                      onChange={(e) => setDocDescription(e.target.value)}
                    />
                    <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
                      <input
                        className="es-input"
                        style={{ flex: 1 }}
                        placeholder="https://... file link or upload below"
                        value={docUrl}
                        onChange={(e) => setDocUrl(e.target.value)}
                        required
                      />
                      <label className="es-btn es-btn-outline es-btn-sm" style={{ cursor: 'pointer' }}>
                        <Upload size={13} /> {uploadingDoc ? 'Uploading...' : 'Upload'}
                        <input type="file" hidden onChange={(e) => void handleDocUploadFile(e)} />
                      </label>
                      <button type="submit" className="es-btn es-btn-primary es-btn-sm">Share Document</button>
                    </div>
                  </form>
                )}
              </section>
            </>
          )}
        </div>
      )}
    </div>
  );
}
