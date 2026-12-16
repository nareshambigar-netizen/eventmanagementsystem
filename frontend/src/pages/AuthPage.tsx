import { useEffect, useMemo, useState, type FormEvent } from 'react';
import {
  ArrowRight,
  ArrowUpRight,
  CalendarDays,
  Check,
  ChevronDown,
  Eye,
  EyeOff,
  GraduationCap,
  LockKeyhole,
  Mail,
  MapPin,
  MessageCircle,
  ShieldCheck,
  Sparkles,
  Ticket,
  UserRound,
  UsersRound,
} from 'lucide-react';
import axiosClient from '../api/axiosClient';
import './AuthPage.css';

interface College {
  collegeId: number;
  collegeName: string;
  collegeType?: string;
  state?: string;
  city?: string;
  active?: boolean;
}

interface LoginResponse {
  userId: number;
  name: string;
  email: string;
  role: string;
  adminScope?: string;
  adminApplicationStatus?: string;
  token: string;
  mobile?: string;
  collegeName?: string;
  department?: string;
  year?: number;
  profilePhoto?: string;
}

interface AuthPageProps {
  onLoginSuccess: (user: LoginResponse, token: string) => void;
}

type AuthMode = 'login' | 'register' | 'forgot';
type AccountChoice = 'STUDENT' | 'ADMIN';
type LoginChoice = 'STUDENT' | 'ADMIN';

const initialRegister = {
  name: '',
  email: '',
  mobile: '',
  password: '',
  department: '',
  year: '',
};

export default function AuthPage({ onLoginSuccess }: AuthPageProps) {
  const [mode, setMode] = useState<AuthMode>('login');
  const [accountChoice, setAccountChoice] = useState<AccountChoice>('STUDENT');
  const [loginChoice, setLoginChoice] = useState<LoginChoice>('STUDENT');
  const [login, setLogin] = useState({ email: '', password: '' });
  const [register, setRegister] = useState(initialRegister);
  const [colleges, setColleges] = useState<College[]>([]);
  const [collegeSearch, setCollegeSearch] = useState('');
  const [selectedCollege, setSelectedCollege] = useState<College | null>(null);
  const [collegeMenuOpen, setCollegeMenuOpen] = useState(false);
  const [collegesLoading, setCollegesLoading] = useState(true);
  const [otpRequired, setOtpRequired] = useState(false);
  const [otpCode, setOtpCode] = useState('');
  const [mobileProof, setMobileProof] = useState('');
  const [otpSent, setOtpSent] = useState(false);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [resetSent, setResetSent] = useState(false);
  const [resetForm, setResetForm] = useState({ email: '', code: '', newPassword: '' });

  useEffect(() => {
    let active = true;
    axiosClient.get<College[]>('/api/colleges')
      .then(({ data }) => {
        if (active) setColleges(Array.isArray(data) ? data.filter((college) => college.active !== false) : []);
      })
      .catch(() => {
        if (active) setError('College list is unavailable right now. Check that the EventSphere server is running.');
      })
      .finally(() => { if (active) setCollegesLoading(false); });
    axiosClient.get<{ required?: boolean }>('/api/otp/mobile/status')
      .then(({ data }) => { if (active) setOtpRequired(Boolean(data.required)); })
      .catch(() => { if (active) setOtpRequired(false); });
    return () => { active = false; };
  }, []);

  const filteredColleges = useMemo(() => {
    const query = collegeSearch.trim().toLocaleLowerCase();
    if (!query) return colleges.slice(0, 12);
    return colleges.filter((college) => {
      const searchable = `${college.collegeName} ${college.city ?? ''} ${college.state ?? ''}`.toLocaleLowerCase();
      return searchable.includes(query);
    }).slice(0, 12);
  }, [collegeSearch, colleges]);

  const clearFeedback = () => { setError(''); setMessage(''); };

  const submitLogin = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    clearFeedback();
    setBusy(true);
    try {
      const { data } = await axiosClient.post<LoginResponse>('/api/users/login', {
        email: login.email.trim(),
        password: login.password,
      });
      const returnedRole = String(data.role || '').toUpperCase();
      const returnedAdmin = returnedRole.includes('ADMIN');
      if ((loginChoice === 'ADMIN') !== returnedAdmin) {
        setError(loginChoice === 'ADMIN'
          ? 'This is a Student account. Select Student to sign in.'
          : 'This is an Admin account. Select Admin to continue.');
        return;
      }
      onLoginSuccess(data, data.token);
    } catch (requestError: any) {
      setError(requestError.response?.data?.message || requestError.response?.data?.detail || 'We could not sign you in. Check your email and password.');
    } finally {
      setBusy(false);
    }
  };

  const sendOtp = async () => {
    clearFeedback();
    if (!/^[6-9]\d{9}$/.test(register.mobile)) {
      setError('Enter a valid 10-digit Indian mobile number first.');
      return;
    }
    setBusy(true);
    try {
      await axiosClient.post('/api/otp/mobile/send', { mobile: register.mobile });
      setOtpSent(true);
      setMessage('Verification code sent. Check your phone.');
    } catch (requestError: any) {
      setError(requestError.response?.data?.message || requestError.response?.data?.detail || 'Could not send a code. Try again shortly.');
    } finally {
      setBusy(false);
    }
  };

  const verifyOtp = async () => {
    clearFeedback();
    if (!otpCode.trim()) {
      setError('Enter the verification code sent to your phone.');
      return;
    }
    setBusy(true);
    try {
      const { data } = await axiosClient.post<{ mobileVerificationToken: string }>('/api/otp/mobile/verify', {
        mobile: register.mobile,
        code: otpCode.trim(),
      });
      setMobileProof(data.mobileVerificationToken);
      setMessage('Mobile number verified. You can finish creating your account.');
    } catch (requestError: any) {
      setError(requestError.response?.data?.message || requestError.response?.data?.detail || 'That code could not be verified. Request a new one and try again.');
    } finally {
      setBusy(false);
    }
  };

  const submitRegister = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    clearFeedback();
    const customCollegeName = collegeSearch.trim();
    if (!selectedCollege && !customCollegeName) {
      setError('Select a Karnataka college or type your college name.');
      return;
    }
    if (otpRequired && !mobileProof) {
      setError('Verify your mobile number before creating your account.');
      return;
    }
    setBusy(true);
    try {
      const { data } = await axiosClient.post('/api/users/register', {
        name: register.name.trim(),
        email: register.email.trim(),
        mobile: register.mobile.trim(),
        password: register.password,
        collegeId: selectedCollege?.collegeId ?? null,
        collegeName: selectedCollege ? selectedCollege.collegeName : customCollegeName,
        department: register.department.trim(),
        year: register.year ? Number(register.year) : null,
        accountType: accountChoice,
        mobileVerificationToken: mobileProof || null,
      });
      setLogin((current) => ({ ...current, email: register.email.trim() }));
      setLoginChoice(accountChoice === 'ADMIN' ? 'ADMIN' : 'STUDENT');
      setRegister(initialRegister);
      setCollegeSearch('');
      setSelectedCollege(null);
      setOtpCode('');
      setMobileProof('');
      setOtpSent(false);
      setMode('login');
      setMessage(accountChoice === 'ADMIN' || data.adminApplicationStatus === 'PENDING'
        ? 'Admin account created! Sign in under Admin — you will see your Profile and AI Assistant while waiting for an existing admin to grant full permission.'
        : 'Your Student account is ready. Sign in to start exploring events.');
    } catch (requestError: any) {
      setError(requestError.response?.data?.message || requestError.response?.data?.detail || 'We could not create your account. Review the details and try again.');
    } finally {
      setBusy(false);
    }
  };

  const requestReset = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    clearFeedback();
    setBusy(true);
    try {
      await axiosClient.post('/api/users/forgot-password', { email: resetForm.email.trim() });
      setResetSent(true);
      setMessage('If this account is registered, a reset code has been sent to its email address.');
    } catch (requestError: any) {
      setError(requestError.response?.data?.message || requestError.response?.data?.detail || 'We could not send the reset code. Check the email service configuration and try again.');
    } finally {
      setBusy(false);
    }
  };

  const submitReset = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    clearFeedback();
    setBusy(true);
    try {
      await axiosClient.post('/api/users/reset-password', {
        email: resetForm.email.trim(),
        code: resetForm.code.trim(),
        newPassword: resetForm.newPassword,
      });
      setMode('login');
      setLogin((current) => ({ ...current, email: resetForm.email.trim() }));
      setResetSent(false);
      setResetForm({ email: '', code: '', newPassword: '' });
      setMessage('Password updated successfully. Sign in with your new password.');
    } catch (requestError: any) {
      setError(requestError.response?.data?.message || requestError.response?.data?.detail || 'We could not reset the password. Check the code and try again.');
    } finally {
      setBusy(false);
    }
  };

  const chooseMode = (nextMode: AuthMode) => {
    clearFeedback();
    setMode(nextMode);
    if (nextMode !== 'forgot') setResetSent(false);
  };

  return (
    <main className="auth-shell">
      <section className="auth-showcase" aria-label="EventSphere introduction">
        <a className="auth-brand" href="#top" aria-label="EventSphere home">
          <span className="brand-mark"><Sparkles size={21} strokeWidth={2.4} /></span>
          <span>Event<span>Sphere</span></span>
        </a>

        <div className="showcase-copy" id="top">
          <span className="eyebrow"><span className="eyebrow-dot" /> YOUR CAMPUS, IN MOTION</span>
          <h1>Make room<br />for <em>what’s next.</em></h1>
          <p>Find your people, learn something new, and make the moments between classes count.</p>
        </div>

        <div className="showcase-art" aria-hidden="true">
          <div className="art-orbit orbit-one" />
          <div className="art-orbit orbit-two" />
          <div className="art-sun"><Sparkles size={42} /></div>
          <div className="ticket-card ticket-main">
            <div className="ticket-topline"><span>ON CAMPUS</span><ArrowUpRight size={17} /></div>
            <div className="ticket-graphic"><CalendarDays size={31} /><span className="graphic-spark">✦</span></div>
            <strong>Something<br />good is happening.</strong>
            <div className="ticket-footer"><span><MapPin size={13} /> Near you</span><span className="ticket-pips"><i /><i /><i /></span></div>
          </div>
          <div className="floating-chip chip-people"><UsersRound size={17} /><span>Find your community</span></div>
          <div className="floating-chip chip-date"><span className="mini-date">12<br /><small>JUN</small></span><span>Save your<br />next date</span></div>
          <div className="art-leaf leaf-one" />
          <div className="art-leaf leaf-two" />
        </div>

        <div className="showcase-bottom">
          <div className="avatar-stack" aria-hidden="true"><span>N</span><span>A</span><span>R</span><span>+</span></div>
          <span>Built for curious minds<br /><b>across Karnataka</b></span>
          <div className="showcase-bottom-rule" />
          <span className="showcase-tag"><Ticket size={15} /> Events worth showing up for</span>
        </div>
      </section>

      <section className="auth-side" aria-label="Account access">
        <div className="auth-topline"><span>Already part of the community?</span><span className="secure-note"><ShieldCheck size={15} /> Secure campus access</span></div>

        <div className="auth-card">
          {mode === 'forgot' ? (
            <>
              <button type="button" className="back-link" onClick={() => chooseMode('login')}>← <span>Back to sign in</span></button>
              <div className="form-heading">
                <span className="form-icon"><LockKeyhole size={21} /></span>
                <span className="eyebrow">ACCOUNT RECOVERY</span>
                <h2>{resetSent ? 'Set a new password' : 'Forgot your password?'}</h2>
                <p>{resetSent ? 'Enter the code from your email and choose a new password.' : 'We’ll email you a code to securely reset your password.'}</p>
              </div>
              {!resetSent ? (
                <form className="auth-form" onSubmit={requestReset}>
                  <label className="field-label" htmlFor="reset-email">Email address</label>
                  <div className="input-wrap"><Mail size={17} /><input id="reset-email" type="email" autoComplete="email" required value={resetForm.email} onChange={(e) => setResetForm({ ...resetForm, email: e.target.value })} placeholder="you@gmail.com" /></div>
                  <Feedback error={error} message={message} />
                  <button className="submit-button" disabled={busy}>{busy ? 'Sending code…' : 'Send reset code'} <ArrowRight size={17} /></button>
                </form>
              ) : (
                <form className="auth-form" onSubmit={submitReset}>
                  <label className="field-label" htmlFor="reset-code">Email code</label>
                  <div className="input-wrap"><Mail size={17} /><input id="reset-code" inputMode="numeric" autoComplete="one-time-code" required value={resetForm.code} onChange={(e) => setResetForm({ ...resetForm, code: e.target.value })} placeholder="Enter the code" /></div>
                  <label className="field-label" htmlFor="reset-new-password">New password</label>
                  <div className="input-wrap"><LockKeyhole size={17} /><input id="reset-new-password" type="password" minLength={6} autoComplete="new-password" required value={resetForm.newPassword} onChange={(e) => setResetForm({ ...resetForm, newPassword: e.target.value })} placeholder="At least 6 characters" /></div>
                  <Feedback error={error} message={message} />
                  <button className="submit-button" disabled={busy}>{busy ? 'Updating…' : 'Update password'} <ArrowRight size={17} /></button>
                  <button type="button" className="text-button" onClick={() => { setResetSent(false); clearFeedback(); }}>Send a new code</button>
                </form>
              )}
            </>
          ) : (
            <>
              <div className="auth-tabs" role="tablist" aria-label="Account access options">
                <button type="button" role="tab" aria-selected={mode === 'login'} className={mode === 'login' ? 'active' : ''} onClick={() => chooseMode('login')}>Sign in</button>
                <button type="button" role="tab" aria-selected={mode === 'register'} className={mode === 'register' ? 'active' : ''} onClick={() => chooseMode('register')}>Create account</button>
              </div>

              {mode === 'login' ? (
                <>
                  <div className="form-heading login-heading">
                    <span className="eyebrow">WELCOME BACK</span>
                    <h2>Welcome to Event Sphere</h2>
                    <p>Sign in and pick up where campus gets interesting.</p>
                  </div>
                  <div className="login-role-tabs" role="group" aria-label="Choose your dashboard">
                    <button type="button" className={loginChoice === 'STUDENT' ? 'selected' : ''} aria-pressed={loginChoice === 'STUDENT'} onClick={() => { setLoginChoice('STUDENT'); clearFeedback(); }}>Student</button>
                    <button type="button" className={loginChoice === 'ADMIN' ? 'selected' : ''} aria-pressed={loginChoice === 'ADMIN'} onClick={() => { setLoginChoice('ADMIN'); clearFeedback(); }}>Admin</button>
                  </div>
                  <form className="auth-form" onSubmit={submitLogin}>
                    <label className="field-label" htmlFor="login-email">Email address</label>
                    <div className="input-wrap"><Mail size={17} /><input id="login-email" type="email" autoComplete="email" required value={login.email} onChange={(e) => setLogin({ ...login, email: e.target.value })} placeholder="you@gmail.com" /></div>
                    <div className="label-row"><label className="field-label" htmlFor="login-password">Password</label><button type="button" className="text-button" onClick={() => { setResetForm({ ...resetForm, email: login.email }); chooseMode('forgot'); }}>Forgot password?</button></div>
                    <div className="input-wrap"><LockKeyhole size={17} /><input id="login-password" type={showPassword ? 'text' : 'password'} autoComplete="current-password" required value={login.password} onChange={(e) => setLogin({ ...login, password: e.target.value })} placeholder="Enter your password" /><button type="button" className="eye-button" aria-label={showPassword ? 'Hide password' : 'Show password'} onClick={() => setShowPassword(!showPassword)}>{showPassword ? <EyeOff size={17} /> : <Eye size={17} />}</button></div>
                    <Feedback error={error} message={message} />
                    {error.toLowerCase().includes('not created an account') && (
                      <button
                        type="button"
                        className="text-button"
                        style={{ justifySelf: 'start', fontWeight: 700 }}
                        onClick={() => {
                          setRegister((prev) => ({ ...prev, email: login.email.trim() }));
                          chooseMode('register');
                        }}
                      >
                        Create your account now →
                      </button>
                    )}
                    <button className="submit-button" disabled={busy}>{busy ? 'Signing you in…' : 'Sign in'} <ArrowRight size={17} /></button>
                    <p className="form-footnote"><ShieldCheck size={14} /> Your account and campus details stay protected.</p>
                  </form>
                </>
              ) : (
                <>
                  <div className="form-heading register-heading">
                    <span className="eyebrow">START HERE</span>
                    <h2>Join your campus.</h2>
                    <p>A few details help us connect you with the right events.</p>
                  </div>
                  <form className="auth-form register-form" onSubmit={submitRegister}>
                    <div className="field-label">I’m joining as</div>
                    <div className="account-choices" role="radiogroup" aria-label="Choose account type">
                      <button type="button" role="radio" aria-checked={accountChoice === 'STUDENT'} className={accountChoice === 'STUDENT' ? 'choice active' : 'choice'} onClick={() => setAccountChoice('STUDENT')}>
                        <GraduationCap size={18} /><span><b>Student</b><small>Discover and join events</small></span>{accountChoice === 'STUDENT' && <Check size={15} className="choice-check" />}
                      </button>
                      <button type="button" role="radio" aria-checked={accountChoice === 'ADMIN'} className={accountChoice === 'ADMIN' ? 'choice active' : 'choice'} onClick={() => setAccountChoice('ADMIN')}>
                        <ShieldCheck size={18} /><span><b>Admin</b><small>Request full admin control</small></span>{accountChoice === 'ADMIN' && <Check size={15} className="choice-check" />}
                      </button>
                    </div>
                    {accountChoice === 'ADMIN' && <p className="admin-hint">Your Admin account will open in waiting-for-permission mode (Profile & AI Assistant only) until an approved Admin grants access.</p>}

                    <div className="form-grid">
                      <Field label="Full name" id="reg-name" icon={<UserRound size={16} />}><input id="reg-name" autoComplete="name" required value={register.name} onChange={(e) => setRegister({ ...register, name: e.target.value })} placeholder="Your name" /></Field>
                      <Field label="Email address" id="reg-email" icon={<Mail size={16} />}><input id="reg-email" type="email" autoComplete="email" required value={register.email} onChange={(e) => setRegister({ ...register, email: e.target.value })} placeholder="you@gmail.com" /></Field>
                      <Field label="Mobile number" id="reg-mobile" icon={<MessageCircle size={16} />}><input id="reg-mobile" type="tel" inputMode="numeric" autoComplete="tel-national" pattern="[6-9][0-9]{9}" maxLength={10} required value={register.mobile} onChange={(e) => { setRegister({ ...register, mobile: e.target.value.replace(/\D/g, '').slice(0, 10) }); setMobileProof(''); setOtpSent(false); }} placeholder="10-digit number" /></Field>
                      <Field label="Password" id="reg-password" icon={<LockKeyhole size={16} />}><input id="reg-password" type="password" minLength={6} autoComplete="new-password" required value={register.password} onChange={(e) => setRegister({ ...register, password: e.target.value })} placeholder="At least 6 characters" /></Field>
                    </div>

                    <div className="field-label">College (Karnataka list or type your own)</div>
                    <div className="college-picker">
                      <div className="input-wrap"><GraduationCap size={17} /><input role="combobox" aria-expanded={collegeMenuOpen} aria-controls="college-options" aria-autocomplete="list" value={selectedCollege?.collegeName ?? collegeSearch} onFocus={() => { setCollegeMenuOpen(true); }} onBlur={() => { window.setTimeout(() => setCollegeMenuOpen(false), 180); }} onChange={(e) => { setSelectedCollege(null); setCollegeSearch(e.target.value); setCollegeMenuOpen(true); }} placeholder={collegesLoading ? 'Loading Karnataka colleges…' : 'Select or type your college name'} required /><ChevronDown size={17} className={collegeMenuOpen ? 'chevron rotated' : 'chevron'} /></div>
                      {collegeMenuOpen && <div className="college-options" id="college-options" role="listbox">
                        {collegesLoading ? <div className="option-message">Loading colleges…</div> : (
                          <>
                            {filteredColleges.map((college) => <button type="button" key={college.collegeId} role="option" aria-selected={selectedCollege?.collegeId === college.collegeId} onMouseDown={(e) => e.preventDefault()} onClick={() => { setSelectedCollege(college); setCollegeSearch(college.collegeName); setCollegeMenuOpen(false); }}>{college.collegeName}<small>{[college.city, college.state].filter(Boolean).join(', ')}</small></button>)}
                            {collegeSearch.trim().length > 1 && !filteredColleges.some((c) => c.collegeName.toLowerCase() === collegeSearch.trim().toLowerCase()) && (
                              <button type="button" onMouseDown={(e) => e.preventDefault()} onClick={() => { setSelectedCollege(null); setCollegeMenuOpen(false); }}>
                                + Add &amp; use "{collegeSearch.trim()}"
                                <small>Creates new college entry in Karnataka</small>
                              </button>
                            )}
                          </>
                        )}
                      </div>}
                      {selectedCollege ? <span className="selected-college"><Check size={13} /> {selectedCollege.collegeName}</span> : collegeSearch.trim() ? <span className="selected-college"><Check size={13} /> Using: {collegeSearch.trim()}</span> : null}
                    </div>

                    <div className="form-grid lower-grid">
                      <Field label="Department" id="reg-department" icon={<Sparkles size={16} />}><input id="reg-department" required value={register.department} onChange={(e) => setRegister({ ...register, department: e.target.value })} placeholder="e.g. Computer Science" /></Field>
                      <label className="field-group" htmlFor="reg-year"><span className="field-label">Year of study <small>(optional)</small></span><div className="input-wrap select-wrap"><CalendarDays size={16} /><select id="reg-year" value={register.year} onChange={(e) => setRegister({ ...register, year: e.target.value })}><option value="">Choose year</option>{[1, 2, 3, 4, 5, 6].map((year) => <option key={year} value={year}>{year}{year === 1 ? 'st' : year === 2 ? 'nd' : year === 3 ? 'rd' : 'th'} year</option>)}</select><ChevronDown size={15} className="chevron" /></div></label>
                    </div>

                    {otpRequired && <div className="otp-panel">
                      <div className="otp-panel-title"><ShieldCheck size={16} /><span>Verify your mobile number</span><small>Required</small></div>
                      {!mobileProof ? <div className="otp-controls">{otpSent && <input aria-label="SMS verification code" inputMode="numeric" autoComplete="one-time-code" value={otpCode} onChange={(e) => setOtpCode(e.target.value.replace(/\D/g, '').slice(0, 8))} placeholder="SMS code" />}<button type="button" onClick={otpSent ? verifyOtp : sendOtp} disabled={busy || !/^[6-9]\d{9}$/.test(register.mobile)}>{otpSent ? 'Verify code' : 'Send code'}</button></div> : <span className="verified-label"><Check size={14} /> Mobile verified</span>}
                    </div>}

                    <Feedback error={error} message={message} />
                    {error.toLowerCase().includes('not created an account') && (
                      <button
                        type="button"
                        className="text-button"
                        style={{ justifySelf: 'start', fontWeight: 700 }}
                        onClick={() => {
                          setRegister((prev) => ({ ...prev, email: login.email.trim() }));
                          chooseMode('register');
                        }}
                      >
                        Create your account now →
                      </button>
                    )}
                    <button className="submit-button" disabled={busy || collegesLoading}>{busy ? 'Creating your account…' : 'Create my account'} <ArrowRight size={17} /></button>
                    <p className="form-footnote"><LockKeyhole size={14} /> By continuing, you agree to use your real college information.</p>
                  </form>
                </>
              )}
            </>
          )}
        </div>

        <footer className="auth-footer"><span>© 2026 EventSphere</span><span>Made for campus life <span className="footer-heart">♥</span></span></footer>
      </section>
    </main>
  );
}

function Field({ label, id, icon, children }: { label: string; id: string; icon: React.ReactNode; children: React.ReactNode }) {
  return <label className="field-group" htmlFor={id}><span className="field-label">{label}</span><span className="input-wrap">{icon}{children}</span></label>;
}

function Feedback({ error, message }: { error: string; message: string }) {
  if (error) return <p className="feedback feedback-error" role="alert">{error}</p>;
  if (message) return <p className="feedback feedback-success" role="status">{message}</p>;
  return null;
}
