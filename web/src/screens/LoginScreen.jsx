import { useRef, useState } from 'react'
import {
  AttendanceIcon,
  EyeIcon,
  EyeOffIcon,
  InfoIcon,
  LockIcon,
  MarksIcon,
  SitesIcon,
  UserIcon,
} from '../components/Icons'
import { BrandMark, Dots, Emblem, InlineNote, Spinner, Toggle, cx } from '../components/ui'
import { APP_VERSION } from '../lib/data'
import { login } from '../lib/api'

const wait = (ms) => new Promise((resolve) => setTimeout(resolve, ms))

const ERROR_COPY = {
  INVALID_CREDENTIALS: {
    title: 'Username or password is incorrect.',
    subtitle: 'Check your AUMS username and password, then try again.',
  },
  SESSION_CONFLICT: {
    title: 'Your AUMS account is active on another device.',
    subtitle: 'Sign out there, then try again.',
  },
  NETWORK: {
    title: "Couldn't reach the AUMS portal.",
    subtitle: 'Check your connection and try again.',
  },
  PORTAL_CHANGED: {
    title: 'AUMS returned an unexpected page.',
    subtitle: 'The portal may have changed — try again in a bit.',
  },
  UNKNOWN: {
    title: 'Something went wrong while signing in.',
    subtitle: 'Please try again.',
  },
}

const getErrorCopy = (error) => {
  const base = ERROR_COPY[error.type] || ERROR_COPY.UNKNOWN
  // If the server sent a specific message, show it instead of the generic subtitle.
  if (error.message) {
    return { title: base.title, subtitle: error.message }
  }
  return base
}

const FEATURES = [
  {
    icon: AttendanceIcon,
    title: 'Attendance at a glance',
    body: 'Semester rings, the 75% minimum tick, and every course ranked by risk.',
  },
  {
    icon: MarksIcon,
    title: 'Marks & grades, decoded',
    body: 'Component breakdowns, exam comparisons and a credit-weighted SGPA.',
  },
  {
    icon: SitesIcon,
    title: 'Course sites in your pocket',
    body: 'Resources, folders and assignments with draft and final submission flows.',
  },
]

export function SessionSplash() {
  return (
    <div className="flex min-h-dvh flex-col items-center justify-center gap-5 bg-surface px-6">
      <div className="relative">
        <div className="absolute inset-0 -m-6 rounded-full bg-accent/10 blur-2xl" aria-hidden="true" />
        <Emblem size={64} className="relative" />
      </div>
      <BrandMark size={0} wordmarkClass="text-[22px]" />
      <div className="flex items-center gap-2.5 text-[13.5px] text-ink-variant">
        <Spinner size={16} className="text-accent" />
        <span>Checking your session…</span>
      </div>
    </div>
  )
}

export default function LoginScreen({ onLogin }) {
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const [remember, setRemember] = useState(true)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  const [usernameFocus, setUsernameFocus] = useState(false)
  const [passwordFocus, setPasswordFocus] = useState(false)
  const passwordRef = useRef(null)

  const canSubmit = username.trim().length > 0 && password.length > 0 && !busy
  const invalid = error?.type === 'INVALID_CREDENTIALS'

  const dismissError = () => {
    if (error) setError(null)
  }

  const submit = async (event) => {
    event?.preventDefault()
    if (!canSubmit) return
    setBusy(true)
    setError(null)
    try {
      await onLogin(username.trim(), password, remember)
    } catch (err) {
      setError({ type: err?.type || 'UNKNOWN', message: err?.message })
      setBusy(false)
    }
  }

  const copy = error ? getErrorCopy(error) : null

  return (
    <div className="relative min-h-dvh overflow-hidden bg-surface">
      <div
        aria-hidden="true"
        className="pointer-events-none absolute inset-0"
        style={{
          background:
            'radial-gradient(680px 520px at 12% 6%, rgba(166,202,211,0.11), transparent 62%), radial-gradient(520px 420px at 95% 96%, rgba(149,172,178,0.07), transparent 65%)',
        }}
      />

      <div className="relative mx-auto flex min-h-dvh w-full max-w-6xl flex-col px-5 pb-[calc(28px+env(safe-area-inset-bottom))] pt-[calc(20px+env(safe-area-inset-top))] sm:px-8 lg:flex-row lg:items-center lg:gap-16 lg:px-12 lg:py-12">
        {/* Desktop brand panel */}
        <section className="hidden flex-1 flex-col justify-center lg:flex">
          <div className="mb-8 inline-flex items-center gap-3">
            <Emblem size={52} />
            <span className="font-display text-[30px] font-bold tracking-[-0.03em] text-ink">AmriGO</span>
          </div>
          <p className="eyebrow text-accent">AUMS companion</p>
          <h1 className="mt-3 max-w-xl font-display text-[46px] font-bold leading-[1.06] tracking-[-0.035em] text-ink text-balance">
            Your semester, in one calm place.
          </h1>
          <p className="mt-4 max-w-lg text-[15.5px] leading-relaxed text-ink-variant">
            Attendance rings, component marks, credit-weighted grades and course sites — rebuilt as a
            fast, responsive web app you can add to your home screen.
          </p>

          <ul className="mt-10 space-y-5">
            {FEATURES.map((feature) => (
              <li key={feature.title} className="flex items-start gap-4">
                <span className="mt-0.5 inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-[14px] border border-line bg-panel text-accent">
                  <feature.icon size={20} />
                </span>
                <span>
                  <span className="block text-[14.5px] font-bold text-ink">{feature.title}</span>
                  <span className="mt-0.5 block max-w-md text-[13.5px] leading-relaxed text-ink-variant">
                    {feature.body}
                  </span>
                </span>
              </li>
            ))}
          </ul>

          <div className="mt-12 flex items-center gap-3 text-[12.5px] text-muted">
            <Emblem size={18} />
            <span>
              AmriGO Web v{APP_VERSION}
            </span>
          </div>
        </section>

        {/* Sign-in panel */}
        <section className="mx-auto flex w-full max-w-[430px] flex-1 flex-col justify-center lg:mx-0 lg:max-w-[420px]">
          <div className="mb-7 flex items-center gap-2.5 lg:hidden">
            <Emblem size={38} />
            <span className="font-display text-[21px] font-bold tracking-[-0.02em] text-ink">AmriGO</span>
          </div>

          <div className="animate-rise">
            <h1 className="font-display text-[32px] font-bold leading-[1.12] tracking-[-0.03em] text-ink">
              Sign in to AUMS
            </h1>
            <p className="mt-2 text-[14px] leading-relaxed text-ink-variant">
              Sign in directly with <span className="font-bold text-secondary">aumsam.amrita.edu</span> over a
              secure connection. Your attendance, marks and grades load live from the portal.
            </p>
          </div>

          <form onSubmit={submit} className="mt-7 space-y-4" noValidate>
            <div>
              <label htmlFor="login-username" className="field-label">
                Username
              </label>
              <div className="relative">
                <UserIcon
                  size={18}
                  className={cx(
                    'pointer-events-none absolute left-3.5 top-1/2 -translate-y-1/2 transition-colors',
                    usernameFocus ? 'text-accent' : 'text-muted',
                  )}
                />
                <input
                  id="login-username"
                  name="username"
                  type="text"
                  inputMode="text"
                  autoCapitalize="none"
                  autoCorrect="off"
                  autoComplete="username"
                  spellCheck="false"
                  placeholder="Enter your AUMS username"
                  value={username}
                  disabled={busy}
                  onChange={(e) => {
                    setUsername(e.target.value)
                    dismissError()
                  }}
                  onFocus={() => setUsernameFocus(true)}
                  onBlur={() => setUsernameFocus(false)}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter') {
                      e.preventDefault()
                      passwordRef.current?.focus()
                    }
                  }}
                  className={cx('field-input', invalid && 'invalid')}
                  aria-invalid={invalid || undefined}
                />
              </div>
            </div>

            <div>
              <label htmlFor="login-password" className="field-label">
                Password
              </label>
              <div className="relative">
                <LockIcon
                  size={18}
                  className={cx(
                    'pointer-events-none absolute left-3.5 top-1/2 -translate-y-1/2 transition-colors',
                    passwordFocus ? 'text-accent' : 'text-muted',
                  )}
                />
                <input
                  id="login-password"
                  ref={passwordRef}
                  name="password"
                  type={showPassword ? 'text' : 'password'}
                  autoComplete="current-password"
                  placeholder="Enter your password"
                  value={password}
                  disabled={busy}
                  onChange={(e) => {
                    setPassword(e.target.value)
                    dismissError()
                  }}
                  onFocus={() => setPasswordFocus(true)}
                  onBlur={() => setPasswordFocus(false)}
                  className={cx('field-input pr-12', invalid && 'invalid')}
                  aria-invalid={invalid || undefined}
                />
                <button
                  type="button"
                  onClick={() => setShowPassword((v) => !v)}
                  disabled={busy}
                  aria-label={showPassword ? 'Hide password' : 'Show password'}
                  aria-pressed={showPassword}
                  className="absolute right-1.5 top-1/2 inline-flex h-10 w-10 -translate-y-1/2 items-center justify-center rounded-full text-ink-variant transition hover:bg-white/5 hover:text-ink"
                >
                  {showPassword ? <EyeOffIcon size={19} /> : <EyeIcon size={19} />}
                </button>
              </div>
            </div>

            {copy ? (
              <InlineNote tone="error" icon={InfoIcon}>
                <strong className="block font-bold text-error">{copy.title}</strong>
                <span className="mt-0.5 block text-ink-variant">{copy.subtitle}</span>
              </InlineNote>
            ) : null}

            <div className="flex items-start justify-between gap-4 rounded-2xl border border-line bg-panel px-4 py-3.5">
              <div className="min-w-0">
                <p className="text-[14px] font-bold text-ink">Remember me</p>
                <p className="mt-0.5 text-[12px] leading-relaxed text-ink-variant">
                  {remember
                    ? 'Your portal session is kept in this browser\'s storage.'
                    : "Nothing is saved. You'll sign in again next time."}
                </p>
              </div>
              <Toggle
                checked={remember}
                onChange={setRemember}
                disabled={busy}
                label="Remember me"
              />
            </div>

            <button type="submit" disabled={!canSubmit} className="btn-primary w-full">
              {busy ? (
                <>
                  <Dots className="text-accent-deep" />
                  <span>Signing in…</span>
                </>
              ) : error?.type === 'NETWORK' ? (
                'Try again'
              ) : (
                'Sign in'
              )}
            </button>
          </form>

          <div className="mt-5">
            <InlineNote tone="info" icon={InfoIcon}>
              <strong className="font-bold text-ink">Live portal data:</strong> this web edition signs you
              in directly with AUMS and fetches your real attendance, marks, grades and course sites.
              Nothing is sent to any third-party server — your session cookies stay in this browser.
            </InlineNote>
          </div>

          <div className="mt-6 border-t border-line-subtle pt-5">
            <div className="flex items-start gap-2.5 text-[12.5px] leading-relaxed text-ink-variant">
              <LockIcon size={16} className="mt-0.5 shrink-0" />
              <p>
                Your password is sent directly to <span className="font-bold text-secondary">aumsam.amrita.edu</span>{' '}
                over HTTPS. It is not stored unless you enable "Remember me," in which case your session
                cookies are kept in this browser's localStorage only.
              </p>
            </div>
          </div>

          <p className="mt-8 text-center text-[11.5px] text-muted lg:hidden">
            AmriGO Web v{APP_VERSION}
          </p>
        </section>
      </div>
    </div>
  )
}
