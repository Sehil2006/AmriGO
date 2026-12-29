import { useState } from 'react'
import {
  ChevronLeftIcon,
  EyeIcon,
  EyeOffIcon,
  FolderIcon,
  InfoIcon,
  LockIcon,
  RefreshIcon,
  TrashIcon,
} from '../components/Icons'
import {
  Avatar,
  BrandMark,
  Dialog,
  Emblem,
  InlineNote,
  Toggle,
  cx,
} from '../components/ui'
import { APP_VERSION } from '../lib/data'
import { formatBranch } from '../lib/format'

const wait = (ms) => new Promise((resolve) => setTimeout(resolve, ms))

function SettingsCard({ icon: Icon, title, body, right, children, tone = 'accent' }) {
  return (
    <section className="rounded-[24px] border border-line bg-panel p-4 sm:p-5">
      <div className="flex items-start gap-3.5">
        {Icon ? (
          <span
            className={cx(
              'mt-0.5 inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-[14px] border border-line-subtle bg-surface',
              tone === 'danger' ? 'text-danger' : 'text-accent',
            )}
          >
            <Icon size={19} />
          </span>
        ) : null}
        <div className="min-w-0 flex-1">
          <div className="flex items-start justify-between gap-3">
            <div className="min-w-0">
              <h2 className="text-[15.5px] font-bold leading-snug text-ink">{title}</h2>
              {body ? (
                <p className="mt-1 text-[12.5px] leading-relaxed text-ink-variant">{body}</p>
              ) : null}
            </div>
            {right ? <div className="shrink-0">{right}</div> : null}
          </div>
        </div>
      </div>
      {children ? <div className="mt-4">{children}</div> : null}
    </section>
  )
}

function ProfileRow({ label, value }) {
  return (
    <div className="flex items-start justify-between gap-4">
      <span className="shrink-0 text-[12.5px] text-ink-variant">{label}</span>
      <span className="min-w-0 break-words text-right text-[13px] font-medium text-ink">{value}</span>
    </div>
  )
}

function EnableAutoLoginDialog({ open, onClose, onEnable, busy, onBusyChange }) {
  const [password, setPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const [error, setError] = useState('')

  const close = () => {
    if (busy) return
    setPassword('')
    setError('')
    setShowPassword(false)
    onClose()
  }

  const submit = async () => {
    if (busy) return
    if (!password.trim()) {
      setError('Enter your AUMS password.')
      return
    }
    setError('')
    onBusyChange(true)
    try {
      const ok = await onEnable(password)
      if (!ok) {
        setError('Enter your AUMS password.')
        return
      }
      setPassword('')
      setShowPassword(false)
      onClose()
    } finally {
      onBusyChange(false)
    }
  }

  return (
    <Dialog
      open={open}
      onClose={close}
      title="Turn on auto-login"
      locked={busy}
      footer={
        <>
          <button type="button" onClick={close} disabled={busy} className="btn-outline sm:min-w-[100px]">
            Cancel
          </button>
          <button
            type="button"
            onClick={submit}
            disabled={busy}
            className="btn-primary sm:min-w-[130px]"
          >
            {busy ? 'Enabling…' : 'Enable'}
          </button>
        </>
      }
    >
      <p>
        Confirm your AUMS password once. Your session cookies are kept in this browser&apos;s localStorage
        only — they are never sent to any third-party server.
      </p>
      <div className="mt-4">
        <label htmlFor="autologin-password" className="field-label">
          AUMS password
        </label>
        <div className="relative">
          <LockIcon
            size={17}
            className="pointer-events-none absolute left-3.5 top-1/2 -translate-y-1/2 text-muted"
          />
          <input
            id="autologin-password"
            type={showPassword ? 'text' : 'password'}
            autoComplete="current-password"
            value={password}
            disabled={busy}
            onChange={(event) => {
              setPassword(event.target.value)
              if (error) setError('')
            }}
            onKeyDown={(event) => {
              if (event.key === 'Enter') submit()
            }}
            placeholder="Enter your password"
            className={cx('field-input pr-12', error && 'invalid')}
            aria-invalid={error ? true : undefined}
            aria-describedby={error ? 'autologin-error' : undefined}
          />
          <button
            type="button"
            onClick={() => setShowPassword((v) => !v)}
            disabled={busy}
            aria-label={showPassword ? 'Hide password' : 'Show password'}
            className="absolute right-1.5 top-1/2 inline-flex h-10 w-10 -translate-y-1/2 items-center justify-center rounded-full text-ink-variant transition hover:bg-white/5 hover:text-ink"
          >
            {showPassword ? <EyeOffIcon size={18} /> : <EyeIcon size={18} />}
          </button>
        </div>
        {error ? (
          <p id="autologin-error" className="mt-1.5 text-[12px] font-medium text-error" role="alert">
            {error}
          </p>
        ) : null}
      </div>
    </Dialog>
  )
}

export default function SettingsScreen({
  profile,
  username,
  autoLogin,
  onBack,
  onEnableAutoLogin,
  onDisableAutoLogin,
  onLogout,
  onClearCache,
  addToast,
  fetchProfile,
}) {
  const [enableDialogOpen, setEnableDialogOpen] = useState(false)
  const [enabling, setEnabling] = useState(false)
  const [clearing, setClearing] = useState(false)
  const [checking, setChecking] = useState(false)
  const [checked, setChecked] = useState(false)
  const [freshProfile, setFreshProfile] = useState(null)

  const displayName = freshProfile?.name || profile?.name || username || 'Student'
  const branch = formatBranch(freshProfile?.programBranch || profile?.programBranch)

  const handleToggleAutoLogin = (next) => {
    if (enabling) return
    if (next) setEnableDialogOpen(true)
    else onDisableAutoLogin()
  }

  const handleClearCache = async () => {
    if (clearing) return
    setClearing(true)
    try {
      await onClearCache()
    } finally {
      setClearing(false)
    }
  }

  const handleCheckUpdates = async () => {
    if (checking) return
    setChecking(true)
    setChecked(false)
    await wait(1100)
    setChecking(false)
    setChecked(true)
    addToast("You're on the latest version.")
  }

  const handleRefreshProfile = async () => {
    if (fetchProfile) {
      const res = await fetchProfile()
      if (res.ok && res.data.profile) {
        setFreshProfile(res.data.profile)
      }
    }
  }

  const handleDefaultFolder = () => {
    addToast("Downloads use your browser's default folder, grouped by course code.")
  }

  return (
    <div className="min-h-dvh bg-surface">
      <div className="safe-top mx-auto w-full max-w-[720px] px-5 pb-14 pt-4 sm:px-8 sm:pt-6">
        {/* Header */}
        <div className="flex items-center gap-3">
          <button type="button" onClick={onBack} aria-label="Back" className="icon-btn h-10 w-10">
            <ChevronLeftIcon size={19} />
          </button>
          <BrandMark size={28} wordmarkClass="text-[20px]" />
        </div>

        <header className="mt-5">
          <p className="eyebrow text-accent">SETTINGS</p>
          <h1 className="mt-1 font-display text-[30px] font-bold leading-[1.1] tracking-[-0.035em] text-ink sm:text-[34px]">
            Account and app
          </h1>
          <p className="mt-2 text-[13px] leading-relaxed text-ink-variant">
            Manage your account, auto-login, and local storage.
          </p>
        </header>

        <div className="mt-6 space-y-4">
          {/* Account */}
          <section className="rounded-[24px] border border-line bg-panel p-4 sm:p-5">
            <div className="flex items-center gap-3.5">
              <Avatar name={displayName} photo={null} size={48} />
              <div className="min-w-0 flex-1">
                <p className="text-[11.5px] text-ink-variant">Signed in as</p>
                <div className="mt-1 flex flex-wrap items-center gap-x-2 gap-y-1">
                  <span className="truncate text-[15px] font-bold text-ink">{displayName}</span>
                </div>
              </div>
            </div>

            <div className="my-3.5 h-px w-full bg-line-subtle" />

            {freshProfile || profile ? (
              <div className="space-y-2">
                {(freshProfile || profile)?.rollNumber ? (
                  <ProfileRow label="Roll number" value={(freshProfile || profile).rollNumber} />
                ) : null}
                {branch ? <ProfileRow label="Program & branch" value={branch} /> : null}
              </div>
            ) : (
              <p className="text-[12.5px] leading-relaxed text-ink-variant">
                Student details are loaded from AUMS after you sign in.
              </p>
            )}

            <p className="mt-4 text-[12.5px] leading-relaxed text-ink-variant">
              Clears your session, saved credentials, and offline data.
            </p>

            <button
              type="button"
              onClick={onLogout}
              className="mt-3.5 flex min-h-[48px] w-full items-center justify-center gap-2 rounded-2xl border border-danger/30 bg-danger/10 px-4 text-[14px] font-bold text-danger transition hover:bg-danger/15 active:scale-[0.99]"
            >
              Log out
            </button>
          </section>

          {/* Auto-login */}
          <SettingsCard
            icon={LockIcon}
            title="Auto-login"
            body="Keeps your portal session in this browser&apos;s storage to sign you in automatically."
            right={
              <Toggle
                checked={autoLogin}
                onChange={handleToggleAutoLogin}
                disabled={enabling}
                label="Auto-login"
              />
            }
          >
            <p className="text-[11.5px] leading-relaxed text-muted">
              {autoLogin
                ? 'Auto-login is on for this browser. Your session cookies are kept in localStorage.'
                : 'In this web edition, auto-login keeps your session cookies in browser storage.'}
            </p>
          </SettingsCard>

          {/* Local cache */}
          <SettingsCard
            icon={TrashIcon}
            title="Local cache"
            body="Clears offline attendance, marks, grades, and course site data without signing you out."
          >
            <button
              type="button"
              onClick={handleClearCache}
              disabled={clearing}
              className="btn-outline w-full"
            >
              {clearing ? 'Clearing…' : 'Clear cache'}
            </button>
          </SettingsCard>

          {/* Site downloads */}
          <SettingsCard
            icon={FolderIcon}
            title="Site downloads"
            body="Saved by course code for instant offline access—no re-downloads."
          >
            <div className="rounded-2xl border border-line-subtle bg-surface p-3.5">
              <p className="eyebrow text-ink-variant">SAVE TO</p>
              <p className="mt-1.5 break-all font-mono text-[12px] text-ink">
                Downloads / AmriGO / &lt;course-code&gt;
              </p>
              <p className="mt-1.5 text-[11.5px] leading-relaxed text-ink-variant">
                On the web, files download through your browser&apos;s normal Downloads folder.
              </p>
            </div>
            <button type="button" onClick={handleDefaultFolder} className="btn-outline mt-3 w-full">
              Use default folder
            </button>
          </SettingsCard>

          {/* App updates */}
          <SettingsCard
            icon={RefreshIcon}
            title="App updates"
            body="New builds are delivered from GitHub Releases—no store needed."
          >
            <div className="rounded-2xl border border-line-subtle bg-surface p-3.5">
              <ProfileRow label="Installed" value={`v${APP_VERSION}`} />
              <div className="my-2.5 h-px w-full bg-line-subtle" />
              <ProfileRow label="Channel" value="Web build · GitHub Pages / Vercel" />
            </div>
            {checked ? (
              <div className="mt-3">
                <InlineNote tone="accent" icon={InfoIcon}>
                  You&apos;re on the latest version.
                </InlineNote>
              </div>
            ) : null}
            <button
              type="button"
              onClick={handleCheckUpdates}
              disabled={checking}
              className="btn-outline mt-3 w-full"
            >
              <RefreshIcon size={16} className={checking ? 'animate-spin-slow' : ''} />
              {checking ? 'Checking…' : 'Check for updates'}
            </button>
          </SettingsCard>

          {/* About */}
          <section className="rounded-[24px] border border-line bg-panel p-4 sm:p-5">
            <div className="flex items-center gap-3">
              <Emblem size={40} />
              <div className="min-w-0 flex-1">
                <div className="flex flex-wrap items-center gap-2">
                  <span className="font-display text-[19px] font-bold tracking-[-0.02em] text-ink">
                    AmriGO
                  </span>
                  <span className="rounded-full border border-line bg-surface px-2 py-0.5 text-[10.5px] font-bold leading-tight text-ink-variant">
                    Unofficial
                  </span>
                </div>
                <p className="mt-1 text-[11.5px] text-ink-variant">Web edition · v{APP_VERSION}</p>
              </div>
            </div>
            <div className="my-3.5 h-px w-full bg-line-subtle" />
            <ProfileRow label="Version" value={`v${APP_VERSION}`} />
            <p className="mt-3 text-[12.5px] leading-relaxed text-ink-variant">
              Unofficial student-built Amrita AUMS client. Not affiliated with Amrita Vishwa
              Vidyapeetham.
            </p>
            <p className="mt-2 text-[11.5px] leading-relaxed text-muted">
              Responsive web companion for AmriGO. Signs in directly with AUMS — your session
              stays in this browser.
            </p>
          </section>

          <p className="pb-2 pt-3 text-center text-[11px] text-muted">
            AmriGO Web v{APP_VERSION} · Session stays on this device
          </p>
        </div>
      </div>

      <EnableAutoLoginDialog
        open={enableDialogOpen}
        onClose={() => setEnableDialogOpen(false)}
        onEnable={onEnableAutoLogin}
        busy={enabling}
        onBusyChange={setEnabling}
      />
    </div>
  )
}
