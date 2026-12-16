import { useEffect, useRef, useState, type FormEvent } from 'react';
import {
  Building2,
  Camera,
  Cpu,
  Edit3,
  KeyRound,
  LayoutDashboard,
  LogOut,
  Mail,
  MessageSquare,
  Save,
  Send,
  ShieldCheck,
  Smartphone,
  Sparkles,
  Trash2,
  User as UserIcon,
  X,
} from 'lucide-react';
import { eventsApi, profileApi, socialApi } from '../api/eventSphereApi';

export default function ProfilePage({
  user,
  onUserUpdated,
  onLogout,
  onNavigate,
}: {
  user: any;
  onUserUpdated: (updated: any) => void;
  onLogout: () => void;
  onNavigate?: (page: string) => void;
}) {
  const isAdmin = Boolean(user?.role?.toUpperCase().includes('ADMIN'));
  const isApprovedAdmin = isAdmin && Boolean(user?.adminScope && user.adminScope !== 'NONE');

  const [editing, setEditing] = useState(false);
  const [colleges, setColleges] = useState<any[]>([]);
  const [collegeInput, setCollegeInput] = useState<string>(user?.collegeName || '');
  const [selectedCollegeId, setSelectedCollegeId] = useState<number | null>(null);
  const [profile, setProfile] = useState<any>({
    name: user?.name || '',
    email: user?.email || '',
    mobile: user?.mobile || '',
    username: user?.username || '',
    department: user?.department || '',
    year: user?.year || 1,
    gender: user?.gender || 'OTHER',
    birthDate: user?.birthDate || '',
    bio: user?.bio || '',
    whatsappOptIn: Boolean(user?.whatsappOptIn),
    profilePhoto: user?.profilePhoto || '',
    collegeName: user?.collegeName || '',
    role: user?.role || 'STUDENT',
    adminScope: user?.adminScope || 'NONE',
    adminApplicationStatus: user?.adminApplicationStatus || 'NONE',
  });
  const [backup, setBackup] = useState<any>(null);

  // OTP Password Change state (Email OTP or Mobile OTP)
  const [otpChannel, setOtpChannel] = useState<'EMAIL' | 'MOBILE'>('EMAIL');
  const [mobileOtpConfigured, setMobileOtpConfigured] = useState<boolean>(false);
  const [otpSent, setOtpSent] = useState(false);
  const [otpBusy, setOtpBusy] = useState(false);
  const [otpCode, setOtpCode] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');

  const [saving, setSaving] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [notice, setNotice] = useState('');
  const [error, setError] = useState('');
  const fileRef = useRef<HTMLInputElement | null>(null);

  useEffect(() => {
    eventsApi.getColleges().then(({ data }) => setColleges(Array.isArray(data) ? data.filter((c) => c.active !== false) : [])).catch(() => {});
    profileApi
      .get()
      .then(({ data }) => {
        if (data) {
          setProfile((prev: any) => ({ ...prev, ...data }));
          setCollegeInput(data.collegeName || '');
          setBackup(data);
        }
      })
      .catch(() => {});
    profileApi.mobileOtpStatus().then(({ data }) => setMobileOtpConfigured(Boolean(data?.required))).catch(() => setMobileOtpConfigured(false));
  }, []);

  const handlePhotoUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setUploading(true);
    setError('');
    try {
      const { data } = await profileApi.uploadMedia(file);
      const url = data.secureUrl || data.url || '';
      if (url) {
        setProfile((prev: any) => ({ ...prev, profilePhoto: url }));
        setNotice('Photo uploaded. Click Save Changes to keep it.');
      }
    } catch (err: any) {
      setError(err.response?.data?.message || 'Photo upload failed.');
    } finally {
      setUploading(false);
    }
  };

  const handleSave = async (e: FormEvent) => {
    e.preventDefault();
    setSaving(true);
    setError('');
    setNotice('');
    try {
      const matchedCollege = colleges.find((c) => c.collegeName?.toLowerCase() === collegeInput.trim().toLowerCase());
      const { data } = await profileApi.update({
        name: profile.name,
        mobile: profile.mobile,
        collegeId: selectedCollegeId ?? matchedCollege?.collegeId ?? null,
        collegeName: collegeInput.trim() || null,
        department: profile.department,
        year: Number(profile.year) || null,
        gender: profile.gender,
        birthDate: profile.birthDate || null,
        bio: profile.bio,
        whatsappOptIn: Boolean(profile.whatsappOptIn),
        profilePhoto: profile.profilePhoto || null,
      });
      let updatedUsername = data.username || profile.username;
      if (profile.username && profile.username.trim() && profile.username.trim() !== (backup?.username || '')) {
        const uRes = await socialApi.updateUsername(profile.username.trim());
        updatedUsername = uRes.data?.username || profile.username.trim();
      }
      const nextData = { ...data, username: updatedUsername };
      setProfile((prev: any) => ({ ...prev, ...nextData }));
      setCollegeInput(nextData.collegeName || collegeInput);
      setBackup(nextData);
      setEditing(false);
      setNotice('Profile saved successfully.');
      const merged = { ...user, ...nextData };
      localStorage.setItem('user', JSON.stringify(merged));
      onUserUpdated(merged);
    } catch (err: any) {
      setError(err.response?.data?.message || 'Failed to save profile.');
    } finally {
      setSaving(false);
    }
  };

  const handleSendOtp = async () => {
    setError('');
    setNotice('');
    if (otpChannel === 'MOBILE' && !mobileOtpConfigured) {
      setError('Mobile SMS OTP is not configured on the server. Please use Email OTP.');
      return;
    }
    setOtpBusy(true);
    try {
      if (otpChannel === 'EMAIL') {
        const { data } = await profileApi.sendEmailOtp(profile.email);
        setOtpSent(true);
        setNotice(data.message || `Verification OTP sent to ${profile.email}.`);
      } else {
        const { data } = await profileApi.sendMobileOtp(profile.mobile);
        setOtpSent(true);
        setNotice(data.message || `Verification OTP sent to +91 ${profile.mobile}.`);
      }
    } catch (err: any) {
      setError(err.response?.data?.message || 'Could not send OTP. Check server email/SMS configuration.');
    } finally {
      setOtpBusy(false);
    }
  };

  const handleVerifyOtpAndUpdatePassword = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    setNotice('');
    if (!otpCode.trim()) {
      setError('Enter the verification OTP.');
      return;
    }
    if (newPassword.length < 6) {
      setError('New password must be at least 6 characters.');
      return;
    }
    if (newPassword !== confirmPassword) {
      setError('New passwords do not match.');
      return;
    }
    setOtpBusy(true);
    try {
      if (otpChannel === 'EMAIL') {
        const { data } = await profileApi.resetPasswordWithEmailOtp(profile.email, otpCode.trim(), newPassword);
        setNotice(data.message || 'Password updated successfully via Email OTP.');
      } else {
        const { data: verifyData } = await profileApi.verifyMobileOtp(profile.mobile, otpCode.trim());
        const { data } = await profileApi.changePasswordWithMobileOtp(verifyData.mobileVerificationToken, newPassword);
        setNotice(data.message || 'Password updated successfully via Mobile OTP.');
      }
      setOtpSent(false);
      setOtpCode('');
      setNewPassword('');
      setConfirmPassword('');
    } catch (err: any) {
      setError(err.response?.data?.message || 'Invalid or expired OTP.');
    } finally {
      setOtpBusy(false);
    }
  };

  return (
    <main className="app-page">
      <header className={`dashboard-welcome ${isAdmin ? 'admin-futuristic-banner' : ''}`}>
        <div style={{ display: 'flex', alignItems: 'center', gap: '18px', flexWrap: 'wrap' }}>
          <div style={{ position: 'relative' }}>
            <div
              style={{
                width: '78px',
                height: '78px',
                borderRadius: '50%',
                background: '#0D99FF',
                color: '#FFFFFF',
                display: 'grid',
                placeItems: 'center',
                fontSize: '28px',
                fontWeight: 800,
                overflow: 'hidden',
                border: '3px solid #FFD438',
                boxShadow: isAdmin ? '0 0 24px rgba(13,153,255,0.45)' : 'none',
              }}
            >
              {profile.profilePhoto ? (
                <img src={profile.profilePhoto} alt={profile.name} style={{ width: '100%', height: '100%', objectFit: 'cover' }} />
              ) : (
                (profile.name || 'U').charAt(0).toUpperCase()
              )}
            </div>
            {editing && (
              <>
                <button
                  type="button"
                  onClick={() => fileRef.current?.click()}
                  disabled={uploading}
                  style={{
                    position: 'absolute',
                    right: '-4px',
                    bottom: '-4px',
                    width: '28px',
                    height: '28px',
                    borderRadius: '50%',
                    background: '#FFD438',
                    color: '#0F172A',
                    border: '2px solid #FFFFFF',
                    display: 'grid',
                    placeItems: 'center',
                  }}
                  title="Upload profile photo"
                >
                  <Camera size={13} />
                </button>
                {profile.profilePhoto && (
                  <button
                    type="button"
                    onClick={async () => {
                      setProfile((prev: any) => ({ ...prev, profilePhoto: '' }));
                      if (fileRef.current) fileRef.current.value = '';
                      try {
                        const { data } = await profileApi.update({
                          name: profile.name,
                          mobile: profile.mobile,
                          department: profile.department,
                          year: Number(profile.year) || null,
                          gender: profile.gender,
                          birthDate: profile.birthDate || null,
                          bio: profile.bio,
                          whatsappOptIn: Boolean(profile.whatsappOptIn),
                          profilePhoto: '',
                        });
                        const merged = { ...user, ...data, profilePhoto: '' };
                        localStorage.setItem('user', JSON.stringify(merged));
                        onUserUpdated(merged);
                        setNotice('Profile photo deleted.');
                      } catch {
                        setNotice('Profile photo cleared. Click Save Changes to apply.');
                      }
                    }}
                    style={{
                      position: 'absolute',
                      left: '-4px',
                      bottom: '-4px',
                      width: '26px',
                      height: '26px',
                      borderRadius: '50%',
                      background: '#EF4444',
                      color: '#FFFFFF',
                      border: '2px solid #FFFFFF',
                      display: 'grid',
                      placeItems: 'center',
                    }}
                    title="Remove profile photo"
                  >
                    <Trash2 size={12} />
                  </button>
                )}
              </>
            )}
            <input ref={fileRef} type="file" accept="image/*" onChange={handlePhotoUpload} style={{ display: 'none' }} />
          </div>
          <div>
            <span className="app-eyebrow">{isAdmin ? 'ADMIN COMMAND IDENTITY' : 'ACCOUNT & PREFERENCES'}</span>
            <h1>{profile.name || 'My Profile'}</h1>
            <p>
              {profile.username ? `@${profile.username} · ` : ''}{profile.email} ·{' '}
              <span className="es-pill-yellow">
                {profile.role}
                {isAdmin ? (isApprovedAdmin ? ' (FULL CONTROL)' : ' (AWAITING PERMISSION)') : ''}
              </span>
            </p>
          </div>
        </div>
        <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
          {!editing ? (
            <button type="button" className="es-btn es-btn-primary" onClick={() => setEditing(true)}>
              <Edit3 size={14} /> Edit Profile
            </button>
          ) : (
            <button
              type="button"
              className="es-btn es-btn-outline"
              onClick={() => {
                if (backup) {
                  setProfile((prev: any) => ({ ...prev, ...backup }));
                  setCollegeInput(backup.collegeName || '');
                }
                setSelectedCollegeId(null);
                setEditing(false);
              }}
            >
              <X size={14} /> Cancel
            </button>
          )}
          <button type="button" className="es-btn es-btn-danger" onClick={onLogout}>
            <LogOut size={14} /> Sign Out
          </button>
        </div>
      </header>

      {isAdmin && (
        <section className="admin-command-deck">
          <div className="admin-command-card">
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '12px', flexWrap: 'wrap' }}>
              <div>
                <span className="app-eyebrow" style={{ color: '#38BDF8' }}>SECURITY & CLEARANCE MATRIX</span>
                <h2 style={{ margin: '4px 0', color: '#FFFFFF', fontSize: '18px', display: 'flex', alignItems: 'center', gap: '8px' }}>
                  <Cpu size={18} color="#FFD438" />
                  {isApprovedAdmin ? 'Full Administrator Control Active' : 'Pending Administrator Approval'}
                </h2>
                <p style={{ margin: 0, color: '#BAE6FD', fontSize: '12px' }}>
                  {isApprovedAdmin
                    ? 'You can manage Events, Check-Ins, Refunds, Admin Permissions, Karnataka Colleges, Catalog, and Communications.'
                    : 'Your admin profile is created. Only Profile & AI Assistant are unlocked until another approved Admin approves your request.'}
                </p>
              </div>
              <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
                {isApprovedAdmin && (
                  <>
                    <button type="button" className="es-btn es-btn-yellow es-btn-sm" onClick={() => onNavigate?.('dashboard')}>
                      <LayoutDashboard size={13} /> Open Console
                    </button>
                    <button type="button" className="es-btn es-btn-outline es-btn-sm" onClick={() => onNavigate?.('social')}>
                      <MessageSquare size={13} /> Community
                    </button>
                  </>
                )}
                <button type="button" className="es-btn es-btn-primary es-btn-sm" onClick={() => onNavigate?.('ai')}>
                  <Sparkles size={13} /> AI Guide
                </button>
              </div>
            </div>
            <div className="admin-command-pills">
              <span><ShieldCheck size={12} /> Role: {profile.role}</span>
              <span><Building2 size={12} /> Campus: {profile.collegeName || 'Set below in Edit Profile'}</span>
              <span><Smartphone size={12} /> SMS OTP: {mobileOtpConfigured ? 'Configured' : 'Email OTP Active'}</span>
            </div>
          </div>
        </section>
      )}

      {notice && <div className="es-notice es-notice-success">{notice}</div>}
      {error && <div className="es-notice es-notice-error">{error}</div>}

      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(320px, 1fr))', gap: '20px', marginTop: '20px' }}>
        <form className="es-card" onSubmit={handleSave}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '16px' }}>
            <h2 style={{ margin: 0, fontSize: '18px', display: 'flex', alignItems: 'center', gap: '8px' }}>
              <UserIcon size={18} color="#0D99FF" /> Personal &amp; Academic Details
            </h2>
            <span className="es-pill-yellow">{editing ? 'Editing Mode' : 'Click Edit Profile to update'}</span>
          </div>
          <div className="es-form-grid">
            <label className="es-field">
              Full Name
              <input className="es-input" disabled={!editing} value={profile.name} onChange={(e) => setProfile({ ...profile, name: e.target.value })} required />
            </label>
            <label className="es-field">
              Mobile (+91)
              <input className="es-input" disabled={!editing} value={profile.mobile} onChange={(e) => setProfile({ ...profile, mobile: e.target.value })} required />
            </label>
            <label className="es-field">
              College (Karnataka or Custom)
              <input
                className="es-input"
                list="profile-college-list"
                disabled={!editing}
                value={collegeInput}
                onChange={(e) => {
                  const val = e.target.value;
                  setCollegeInput(val);
                  const found = colleges.find((c) => c.collegeName?.toLowerCase() === val.trim().toLowerCase());
                  setSelectedCollegeId(found ? found.collegeId : null);
                }}
                placeholder="Select or type your college name"
              />
              <datalist id="profile-college-list">
                {colleges.map((c) => (
                  <option key={c.collegeId} value={c.collegeName} />
                ))}
              </datalist>
            </label>
            <label className="es-field">
              Community @username
              <input
                className="es-input"
                disabled={!editing}
                value={profile.username || ''}
                onChange={(e) => setProfile({ ...profile, username: e.target.value })}
                placeholder="e.g. naresh_tech"
              />
            </label>
            <label className="es-field">
              Department
              <input className="es-input" disabled={!editing} value={profile.department || ''} onChange={(e) => setProfile({ ...profile, department: e.target.value })} placeholder="e.g. Computer Science" />
            </label>
            <label className="es-field">
              Year of Study
              <select className="es-select" disabled={!editing} value={profile.year || 1} onChange={(e) => setProfile({ ...profile, year: Number(e.target.value) })}>
                {[1, 2, 3, 4, 5, 6].map((y) => (
                  <option key={y} value={y}>Year {y}</option>
                ))}
              </select>
            </label>
            <label className="es-field">
              Gender
              <select className="es-select" disabled={!editing} value={profile.gender || 'OTHER'} onChange={(e) => setProfile({ ...profile, gender: e.target.value })}>
                <option value="MALE">Male</option>
                <option value="FEMALE">Female</option>
                <option value="OTHER">Other</option>
              </select>
            </label>
            <label className="es-field">
              Birth Date
              <input type="date" className="es-input" disabled={!editing} value={profile.birthDate || ''} onChange={(e) => setProfile({ ...profile, birthDate: e.target.value })} />
            </label>
            <label className="es-field span-2">
              Bio
              <textarea className="es-textarea" rows={3} disabled={!editing} value={profile.bio || ''} onChange={(e) => setProfile({ ...profile, bio: e.target.value })} placeholder="Share your interests, club roles, or goals..." />
            </label>
            <label className="es-field span-2" style={{ flexDirection: 'row', alignItems: 'center', gap: '8px' }}>
              <input
                type="checkbox"
                disabled={!editing}
                checked={Boolean(profile.whatsappOptIn)}
                onChange={(e) => setProfile({ ...profile, whatsappOptIn: e.target.checked })}
              />
              Receive optional WhatsApp event updates (opt-in)
            </label>
          </div>
          {editing && (
            <div style={{ marginTop: '16px', display: 'flex', justifyContent: 'flex-end' }}>
              <button type="submit" className="es-btn es-btn-primary" disabled={saving}>
                <Save size={14} /> {saving ? 'Saving...' : 'Save Changes'}
              </button>
            </div>
          )}
        </form>

        <div className="es-card" style={{ alignSelf: 'start' }}>
          <h2 style={{ margin: '0 0 8px', fontSize: '18px', display: 'flex', alignItems: 'center', gap: '8px' }}>
            <KeyRound size={18} color="#0D99FF" /> Change Password via OTP
          </h2>
          <p style={{ margin: '0 0 14px', fontSize: '12px', color: '#64748B' }}>
            Verify your identity with a one-time code sent to your registered email{mobileOtpConfigured ? ' or mobile number' : ''}.
          </p>

          <div className="es-tabs" style={{ marginTop: 0 }}>
            <button
              type="button"
              className={`es-tab ${otpChannel === 'EMAIL' ? 'active' : ''}`}
              onClick={() => {
                setOtpChannel('EMAIL');
                setOtpSent(false);
                setOtpCode('');
              }}
            >
              <Mail size={13} /> Email OTP
            </button>
            {mobileOtpConfigured && (
              <button
                type="button"
                className={`es-tab ${otpChannel === 'MOBILE' ? 'active' : ''}`}
                onClick={() => {
                  setOtpChannel('MOBILE');
                  setOtpSent(false);
                  setOtpCode('');
                }}
              >
                <Smartphone size={13} /> Mobile OTP
              </button>
            )}
          </div>

          {!otpSent ? (
            <div style={{ display: 'grid', gap: '12px', background: '#F3FAFF', padding: '14px', borderRadius: '12px', border: '1px solid #BFE5FF' }}>
              <div style={{ fontSize: '12px', color: '#0F172A' }}>
                {otpChannel === 'EMAIL'
                  ? `We will send a 6-digit OTP to ${profile.email}`
                  : `We will send an SMS OTP to +91 ${profile.mobile}`}
              </div>
              <button type="button" className="es-btn es-btn-primary" disabled={otpBusy} onClick={handleSendOtp}>
                <Send size={14} /> {otpBusy ? 'Sending OTP...' : `Send OTP to ${otpChannel === 'EMAIL' ? 'Email' : 'Mobile'}`}
              </button>
            </div>
          ) : (
            <form onSubmit={handleVerifyOtpAndUpdatePassword} style={{ display: 'grid', gap: '12px' }}>
              <label className="es-field">
                Verification OTP
                <input
                  className="es-input"
                  value={otpCode}
                  onChange={(e) => setOtpCode(e.target.value)}
                  placeholder="Enter OTP code"
                  required
                />
              </label>
              <label className="es-field">
                New Password
                <input
                  type="password"
                  className="es-input"
                  value={newPassword}
                  onChange={(e) => setNewPassword(e.target.value)}
                  required
                  minLength={6}
                />
              </label>
              <label className="es-field">
                Confirm New Password
                <input
                  type="password"
                  className="es-input"
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  required
                  minLength={6}
                />
              </label>
              <div style={{ display: 'flex', gap: '8px' }}>
                <button type="button" className="es-btn es-btn-outline" onClick={() => setOtpSent(false)}>
                  Cancel
                </button>
                <button type="submit" className="es-btn es-btn-yellow" style={{ flex: 1 }} disabled={otpBusy}>
                  <ShieldCheck size={14} /> {otpBusy ? 'Verifying...' : 'Verify OTP & Update Password'}
                </button>
              </div>
            </form>
          )}
        </div>
      </div>
    </main>
  );
}
