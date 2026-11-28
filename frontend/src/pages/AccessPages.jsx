import { useState } from 'react'
import { Link, Navigate, useLocation, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import { apiError } from '../api/client'
import { IconArrowRight, IconEye, IconEyeOff, IconGrid, IconLifeBuoy, IconShield, IconTicket, IconUsers } from '../components/icons'
import { useAuth } from '../context/AuthContext'
import { useToast } from '../context/ToastContext'
import { homeFor } from '../utils/nav'
import homepage from '../assets/homepage.jpeg'

const ROLES = [
  { key: 'user', value: 'USER', label: 'Customer', title: 'User access', description: 'Raise a request and follow its progress.', icon: IconTicket },
  { key: 'staff', value: 'STAFF', label: 'Service staff', title: 'Staff access', description: 'Sign in to work requests assigned by your administrator.', icon: IconUsers },
  { key: 'admin', value: 'ADMIN', label: 'Administrator', title: 'Admin access', description: 'Sign in or use the secure first-time setup.', icon: IconShield },
]

const PASSWORD_RULES = [
  { message: 'at least 8 characters', test: (password) => password.length >= 8 },
  { message: 'one uppercase letter', test: (password) => /[A-Z]/.test(password) },
  { message: 'one lowercase letter', test: (password) => /[a-z]/.test(password) },
  { message: 'one number', test: (password) => /\d/.test(password) },
  { message: 'one special character', test: (password) => /[^A-Za-z0-9]/.test(password) },
]

function passwordIssues(password) {
  return PASSWORD_RULES.filter((rule) => !rule.test(password)).map((rule) => rule.message)
}

function usePublicTheme() {
  const [theme, setTheme] = useState(() => {
    try {
      return localStorage.getItem('resolvenow_dashboard_theme') || 'light'
    } catch {
      return 'light'
    }
  })

  const toggleTheme = () => {
    setTheme((current) => {
      const next = current === 'dark' ? 'light' : 'dark'
      try {
        localStorage.setItem('resolvenow_dashboard_theme', next)
      } catch {
        // Theme preference is still applied for this visit when storage is unavailable.
      }
      return next
    })
  }

  return [theme, toggleTheme]
}

function PublicHeader({ theme, onToggleTheme, backTo = '/' }) {
  return (
    <header className="public-navbar access-navbar">
      <Link className="brand public-brand" to="/">
        <span className="brand-logo public-brand-logo"><IconLifeBuoy size={19} /></span>
        <span className="brand-name public-brand-name">Resolve<span>Now</span></span>
      </Link>
      <div className="access-navbar-actions">
        <Link className="access-back-link" to={backTo}>Back</Link>
        <button
          type="button"
          className="public-theme-toggle"
          onClick={onToggleTheme}
          aria-label={`Switch to ${theme === 'dark' ? 'light' : 'dark'} mode`}
        >
          <span aria-hidden="true">{theme === 'dark' ? '☼' : '☾'}</span>
          {theme === 'dark' ? 'Light' : 'Dark'}
        </button>
      </div>
    </header>
  )
}

function PasswordField({ id, label, value, onChange, autoComplete, placeholder, hint = '' }) {
  const [visible, setVisible] = useState(false)

  return (
    <div className="access-field">
      <label htmlFor={id}>{label}</label>
      <span className="access-password-wrap">
        <input
          id={id}
          type={visible ? 'text' : 'password'}
          value={value}
          onChange={onChange}
          autoComplete={autoComplete}
          placeholder={placeholder}
          aria-describedby={hint ? `${id}-hint` : undefined}
          required
        />
        <button
          type="button"
          className="password-visibility-toggle"
          onClick={() => setVisible((current) => !current)}
          aria-label={visible ? 'Hide password' : 'Show password'}
          aria-pressed={visible}
        >
          {visible ? <IconEyeOff size={17} /> : <IconEye size={17} />}
        </button>
      </span>
      {hint && <small className="password-policy" id={`${id}-hint`}>{hint}</small>}
    </div>
  )
}

export function RoleSelectionPage() {
  const { user } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [theme, toggleTheme] = usePublicTheme()

  if (user) return <Navigate to={homeFor(user.role)} replace />

  const requestedPath = location.state?.from || ''
  const recommendedRole = requestedPath.startsWith('/admin')
    ? 'admin'
    : requestedPath.startsWith('/staff')
      ? 'staff'
      : requestedPath.startsWith('/user')
        ? 'user'
        : ''

  return (
    <div className={`public-experience access-page theme-${theme}`}>
      <PublicHeader theme={theme} onToggleTheme={toggleTheme} />
      <main className="role-choice-main">
        <div className="role-choice-intro">
          <span className="access-kicker"><IconLifeBuoy size={15} /> RESOLVENOW ACCESS</span>
          <h1>Welcome to your<br /><em>side of the service.</em></h1>
          <p>Choose a workspace to continue. Users can register publicly; staff accounts are created by an administrator.</p>
        </div>
        <div className="role-choice-grid">
          {ROLES.map((role, index) => {
            const RoleIcon = role.icon
            return (
              <button
                type="button"
                key={role.value}
                className={`role-choice-card role-choice-${role.key}${recommendedRole === role.key ? ' is-recommended' : ''}`}
                onClick={() => navigate(`/access/${role.key}`, { state: { from: requestedPath } })}
                style={{ '--role-card-index': index }}
              >
                <span className="role-choice-card-top">
                  <span className="role-choice-icon"><RoleIcon size={21} /></span>
                  {recommendedRole === role.key && <span className="role-recommended">Continue here</span>}
                  {!recommendedRole && <span className="role-choice-number">0{index + 1}</span>}
                </span>
                <span className="role-choice-copy">
                  <small>{role.label}</small>
                  <strong>{role.title}</strong>
                  <span>{role.description}</span>
                </span>
                <span className="role-choice-continue">Continue <IconArrowRight size={16} /></span>
              </button>
            )
          })}
        </div>
        <p className="role-choice-footnote"><IconGrid size={14} /> Your workspace and permissions stay tailored to your role.</p>
      </main>
    </div>
  )
}

export function RoleAuthPage() {
  const { role: roleKey } = useParams()
  const [searchParams] = useSearchParams()
  const navigate = useNavigate()
  const { user, login, register, setupAdmin } = useAuth()
  const { push: pushToast } = useToast()
  const [theme, toggleTheme] = usePublicTheme()
  const role = ROLES.find((item) => item.key === String(roleKey || '').toLowerCase())
  const requestedMode = searchParams.get('mode')
  const stateKey = `${roleKey}:${requestedMode || ''}`
  const initialMode = (() => {
    if (role?.value === 'USER' && requestedMode === 'register') return 'register'
    if (role?.value === 'ADMIN' && requestedMode === 'setup') return 'setup'
    return 'login'
  })()
  const [modeState, setModeState] = useState(() => ({ key: stateKey, value: initialMode }))
  const mode = modeState.key === stateKey ? modeState.value : initialMode
  const setMode = (nextMode) => {
    setModeState((current) => ({
      key: stateKey,
      value: typeof nextMode === 'function'
        ? nextMode(current.key === stateKey ? current.value : initialMode)
        : nextMode,
    }))
  }
  const [loginForm, setLoginForm] = useState({ identifier: '', password: '' })
  const [registerForm, setRegisterForm] = useState({ name: '', username: '', email: '', password: '', confirm: '' })
  const [setupForm, setSetupForm] = useState({ name: '', username: '', email: '', password: '', confirm: '', setupKey: '' })
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  if (!role) return <Navigate to="/access" replace />
  if (user) return <Navigate to={homeFor(user.role)} replace />

  const toggleMode = () => {
    setError('')
    setMode((current) => current === 'login' ? 'register' : 'login')
  }

  const reportAuthError = (message, fieldId) => {
    setError(message)
    pushToast(message, 'error')
    if (fieldId) requestAnimationFrame(() => document.getElementById(fieldId)?.focus())
  }

  const submitLogin = async (event) => {
    event.preventDefault()
    setError('')
    if (!loginForm.identifier.trim()) {
      reportAuthError('Username or email is required. Enter your username or email address.', 'login-identifier')
      return
    }
    if (!loginForm.password) {
      reportAuthError('Password is required. Enter your password to sign in.', 'login-password')
      return
    }
    setBusy(true)
    try {
      const signedInUser = await login(loginForm.identifier.trim(), loginForm.password)
      pushToast(`Sign in successful. Welcome back, ${signedInUser.name}.`, 'success')
      navigate(homeFor(signedInUser.role), { replace: true })
    } catch (requestError) {
      reportAuthError(`Sign in failed: ${apiError(requestError)}`, 'login-identifier')
    } finally {
      setBusy(false)
    }
  }

  const submitRegister = async (event) => {
    event.preventDefault()
    setError('')
    const { name, username, email, password, confirm } = registerForm
    if (!name.trim()) {
      reportAuthError('Full name is required.', 'register-name')
      return
    }
    if (!username.trim()) {
      reportAuthError('Username is required.', 'register-username')
      return
    }
    if (!email.trim()) {
      reportAuthError('Email address is required. Enter an email address for account recovery and notifications.', 'register-email')
      return
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) {
      reportAuthError('Email address is not valid. Check the address and try again.', 'register-email')
      return
    }
    if (!password) {
      reportAuthError('Password is required. Create a password that meets the rules shown below the field.', 'register-password')
      return
    }
    const issues = passwordIssues(password)
    if (issues.length) {
      reportAuthError(`Password requirements not met: ${issues.join(', ')}.`, 'register-password')
      return
    }
    if (!confirm) {
      reportAuthError('Confirm password is required. Enter the same password again.', 'confirm-password')
      return
    }
    if (password !== confirm) {
      reportAuthError('Passwords do not match. Re-enter the same password in both fields.', 'confirm-password')
      return
    }
    setBusy(true)
    try {
      const createdUser = await register({
        name: name.trim(),
        username: username.trim(),
        email: email.trim(),
        password,
      })
      if (createdUser?.role && String(createdUser.role).replace(/^ROLE_/, '').toUpperCase() !== 'USER') {
        reportAuthError('The server did not create a USER account. Please contact support.')
        return
      }
      pushToast('Sign up successful. Your account is ready. Please sign in.', 'success')
      setRegisterForm({ name: '', username: '', email: '', password: '', confirm: '' })
      setMode('login')
      navigate('/access/user', { replace: true })
    } catch (requestError) {
      reportAuthError(`Sign up failed: ${apiError(requestError)}`)
    } finally {
      setBusy(false)
    }
  }

  const submitAdminSetup = async (event) => {
    event.preventDefault()
    setError('')
    const { name, username, email, password, confirm } = setupForm
    if (!name.trim() || !username.trim() || !email.trim()) {
      reportAuthError('Full name, username and email address are required.')
      return
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) {
      reportAuthError('Email address is not valid. Check the address and try again.')
      return
    }
    if (!password) {
      reportAuthError('Password is required.')
      return
    }
    const issues = passwordIssues(password)
    if (issues.length) {
      reportAuthError(`Password requirements not met: ${issues.join(', ')}.`)
      return
    }
    if (!confirm || password !== confirm) {
      reportAuthError('Passwords do not match. Re-enter the same password in both fields.')
      return
    }
    if (!setupForm.setupKey.trim()) {
      reportAuthError('Administrator setup key is required.', 'setup-key')
      return
    }
    setBusy(true)
    try {
      await setupAdmin({
        name: name.trim(),
        username: username.trim(),
        email: email.trim(),
        password,
        setupKey: setupForm.setupKey.trim(),
      })
      pushToast('Administrator setup successful. Please sign in.', 'success')
      setSetupForm({ name: '', username: '', email: '', password: '', confirm: '', setupKey: '' })
      setMode('login')
      navigate('/access/admin', { replace: true })
    } catch (requestError) {
      const backendMessage = apiError(requestError)
      const message = /admin(?:istrator)?.*(already|configured|exists)|already.*admin/i.test(backendMessage)
        ? 'Administrator account is already configured. Please sign in.'
        : backendMessage
      reportAuthError(`Administrator setup failed: ${message}`)
    } finally {
      setBusy(false)
    }
  }

  const RoleIcon = role.icon

  return (
    <div className={`public-experience access-page theme-${theme}`}>
      <PublicHeader theme={theme} onToggleTheme={toggleTheme} backTo="/access" />
      <main className="role-auth-main">
        <div className="role-auth-intro">
          <Link className="auth-role-back" to="/access">← All workspaces</Link>
          <span className="access-kicker"><RoleIcon size={15} /> {role.label.toUpperCase()} WORKSPACE</span>
          <h1>{mode === 'login' ? 'Good to have you' : mode === 'setup' ? 'Set up the' : 'Make yourself'}<br /><em>{mode === 'login' ? 'back with us.' : mode === 'setup' ? 'first administrator.' : 'at home here.'}</em></h1>
          <p>Secure access to the people, updates, and work that matter to you.</p>
        </div>
        <section className={`role-auth-card${mode !== 'login' ? ' is-register' : ''}`} aria-label={`${role.title} sign in and account setup`}>
          <div className="role-auth-form-window">
            <div className="role-auth-form-track">
              <div className="role-auth-form-pane" aria-hidden={mode !== 'login'}>
                <form className="role-auth-form" onSubmit={submitLogin} noValidate>
                  <span className="auth-role-label">{role.label} sign in</span>
                  <h2>Welcome back</h2>
                  <p>Sign in to continue to your workspace.</p>
                  {error && mode === 'login' && <div className="alert alert-error" role="alert">{error}</div>}
                  <label className="access-field">
                    <span>Username or Email Address</span>
                    <input
                      id="login-identifier"
                      type="text"
                      value={loginForm.identifier}
                      onChange={(event) => setLoginForm((form) => ({ ...form, identifier: event.target.value }))}
                      autoComplete="username"
                      placeholder="Enter your username or email"
                      required
                    />
                  </label>
                  <PasswordField
                    id="login-password"
                    label="Password"
                    value={loginForm.password}
                    onChange={(event) => setLoginForm((form) => ({ ...form, password: event.target.value }))}
                    autoComplete="current-password"
                    placeholder="Enter your password"
                  />
                  <button className="public-button public-button-primary auth-submit" type="submit" disabled={busy}>
                    {busy ? 'Signing in…' : 'Sign in'} <IconArrowRight size={16} />
                  </button>
                  <div className="access-form-bottom">
                    {role.value === 'USER' ? (
                      <>
                        <span>New to this workspace?</span>
                        <button type="button" onClick={toggleMode}>Create account</button>
                      </>
                    ) : role.value === 'ADMIN' ? (
                      <>
                        <span>First administrator setup?</span>
                        <button type="button" onClick={() => { setError(''); setMode('setup') }}>Set up admin</button>
                      </>
                    ) : <span>Staff accounts are created by an administrator.</span>}
                  </div>
                </form>
              </div>
              <div className="role-auth-form-pane" aria-hidden={mode === 'login'}>
                {role.value === 'USER' && mode === 'register' && (
                  <form className="role-auth-form" onSubmit={submitRegister} noValidate>
                    <span className="auth-role-label">User registration</span>
                    <h2>Create your account</h2>
                    <p>Your ResolveNow workspace starts here.</p>
                    {error && <div className="alert alert-error" role="alert">{error}</div>}
                    <label className="access-field">
                      <span>Full name</span>
                      <input
                        id="register-name"
                        type="text"
                        value={registerForm.name}
                        onChange={(event) => setRegisterForm((form) => ({ ...form, name: event.target.value }))}
                        autoComplete="name"
                        placeholder="Your name"
                        required
                      />
                    </label>
                    <label className="access-field">
                      <span>Username</span>
                      <input
                        id="register-username"
                        type="text"
                        value={registerForm.username}
                        onChange={(event) => setRegisterForm((form) => ({ ...form, username: event.target.value }))}
                        autoComplete="username"
                        placeholder="Choose a username"
                        required
                      />
                    </label>
                    <label className="access-field">
                      <span>Email address</span>
                      <input
                        id="register-email"
                        type="email"
                        value={registerForm.email}
                        onChange={(event) => setRegisterForm((form) => ({ ...form, email: event.target.value }))}
                        autoComplete="email"
                        placeholder="you@example.com"
                        required
                      />
                    </label>
                    <div className="access-field-row">
                      <PasswordField
                        id="register-password"
                        label="Password"
                        value={registerForm.password}
                        onChange={(event) => setRegisterForm((form) => ({ ...form, password: event.target.value }))}
                        autoComplete="new-password"
                        placeholder="At least 8 characters"
                        hint="Use at least 8 characters, including uppercase, lowercase, a number, and a symbol."
                      />
                      <PasswordField
                        id="confirm-password"
                        label="Confirm password"
                        value={registerForm.confirm}
                        onChange={(event) => setRegisterForm((form) => ({ ...form, confirm: event.target.value }))}
                        autoComplete="new-password"
                        placeholder="Repeat password"
                      />
                    </div>
                    <button className="public-button public-button-primary auth-submit" type="submit" disabled={busy}>
                      {busy ? 'Creating account…' : 'Create account'} <IconArrowRight size={16} />
                    </button>
                    <div className="access-form-bottom">
                      <span>Already have an account?</span>
                      <button type="button" onClick={toggleMode}>Sign in</button>
                    </div>
                  </form>
                )}
                {role.value === 'ADMIN' && mode === 'setup' && (
                  <form className="role-auth-form" onSubmit={submitAdminSetup} noValidate>
                    <span className="auth-role-label">Initial administrator setup</span>
                    <h2>Set up the first admin</h2>
                    <p>The server accepts this setup only while administrator setup is available.</p>
                    {error && <div className="alert alert-error" role="alert">{error}</div>}
                    {[
                      ['setup-name', 'Full name', 'name', 'Your name', 'name'],
                      ['setup-username', 'Username', 'username', 'Choose a username', 'username'],
                      ['setup-email', 'Email address', 'email', 'admin@example.com', 'email'],
                    ].map(([id, label, key, placeholder, autoComplete]) => (
                      <label className="access-field" key={id}>
                        <span>{label}</span>
                        <input
                          id={id}
                          type={key === 'email' ? 'email' : 'text'}
                          value={setupForm[key]}
                          onChange={(event) => setSetupForm((form) => ({ ...form, [key]: event.target.value }))}
                          autoComplete={autoComplete}
                          placeholder={placeholder}
                          required
                        />
                      </label>
                    ))}
                    <div className="access-field-row">
                      <PasswordField
                        id="setup-password"
                        label="Password"
                        value={setupForm.password}
                        onChange={(event) => setSetupForm((form) => ({ ...form, password: event.target.value }))}
                        autoComplete="new-password"
                        placeholder="At least 8 characters"
                        hint="Use at least 8 characters, including uppercase, lowercase, a number, and a symbol."
                      />
                      <PasswordField
                        id="setup-confirm-password"
                        label="Confirm password"
                        value={setupForm.confirm}
                        onChange={(event) => setSetupForm((form) => ({ ...form, confirm: event.target.value }))}
                        autoComplete="new-password"
                        placeholder="Repeat password"
                      />
                    </div>
                    <PasswordField
                      id="setup-key"
                      label="Administrator setup key"
                      value={setupForm.setupKey}
                      onChange={(event) => setSetupForm((form) => ({ ...form, setupKey: event.target.value }))}
                      autoComplete="off"
                      placeholder="Enter the key configured on the auth service"
                    />
                    <button className="public-button public-button-primary auth-submit" type="submit" disabled={busy}>
                      {busy ? 'Setting up…' : 'Set up administrator'} <IconArrowRight size={16} />
                    </button>
                    <div className="access-form-bottom">
                      <span>Already configured?</span>
                      <button type="button" onClick={() => { setError(''); setMode('login') }}>Sign in</button>
                    </div>
                  </form>
                )}
              </div>
            </div>
          </div>
          <div className="role-auth-visual" style={{ '--auth-artwork': `url("${homepage}")` }} aria-live="polite">
            <div className="role-auth-visual-shade" />
            <div className="role-auth-visual-copy">
              <span className="visual-brand-mark"><IconLifeBuoy size={20} /></span>
              <span className="access-kicker">RESOLVENOW · {role.label.toUpperCase()}</span>
              <h2>{mode === 'login' ? 'Your next clear answer starts here.' : mode === 'setup' ? 'A secure start for your service team.' : 'A better support experience starts here.'}</h2>
              <p>{mode === 'login' ? 'Sign in and pick up every conversation right where it left off.' : mode === 'setup' ? 'The setup endpoint is the authority on whether the first administrator can be created.' : `Your ${role.label.toLowerCase()} workspace keeps every update close and every next step clear.`}</p>
              {(role.value === 'USER' || mode === 'setup') && (
                <button className="visual-mode-toggle" type="button" onClick={mode === 'setup' ? () => setMode('login') : toggleMode}>
                  {mode === 'login' ? 'New here? Create an account' : 'Already with us? Sign in'} <IconArrowRight size={15} />
                </button>
              )}
            </div>
            <span className="auth-visual-caption">Thoughtful support. Clear next steps.</span>
          </div>
        </section>
        <p className="role-auth-footnote">A considered space to keep every request moving forward.</p>
      </main>
    </div>
  )
}
