import { useEffect, useRef, useState } from 'react'
import {
  AttendanceIcon,
  HomeIcon,
  MarksIcon,
  SettingsIcon,
  SitesIcon,
} from './Icons'
import { Avatar, BrandMark, Emblem, Sheet, cx } from './ui'
import { LogoutIcon } from './Icons'
import { APP_VERSION } from '../lib/data'
import { formatBranch } from '../lib/format'

export const NAV_ITEMS = [
  { id: 'home', label: 'Home', icon: HomeIcon },
  { id: 'attendance', label: 'Attendance', icon: AttendanceIcon },
  { id: 'marks', label: 'Marks', icon: MarksIcon },
  { id: 'sites', label: 'Sites', icon: SitesIcon },
]

function ProfileCard({ profile, username, semesterLabel, onOpen, compact = false }) {
  const branch = formatBranch(profile?.programBranch)
  return (
    <button
      type="button"
      onClick={onOpen}
      className={cx(
        'group flex w-full items-center gap-3 rounded-2xl border border-line bg-panel px-3 py-2.5 text-left transition hover:border-accent/40',
        compact && 'border-transparent bg-transparent px-0 py-0 hover:border-transparent',
      )}
    >
      <Avatar name={profile?.name || username} photo={profile?.photo} size={compact ? 32 : 40} />
      <span className="min-w-0 flex-1">
        <span className="block truncate text-[13.5px] font-bold text-ink">
          {profile?.name || username}
        </span>
        <span className="block truncate text-[11.5px] text-ink-variant">
          {semesterLabel || branch || 'Student'}
        </span>
      </span>
    </button>
  )
}

export function AppShell({
  tab,
  onTabChange,
  profile,
  username,
  semesterLabel,
  profileOpen,
  onOpenProfile,
  onCloseProfile,
  onOpenSettings,
  onLogout,
  children,
}) {
  const branch = formatBranch(profile?.programBranch)

  useEffect(() => {
    const handler = (event) => {
      if (event.key === 'Escape' && profileOpen) onCloseProfile()
    }
    window.addEventListener('keydown', handler)
    return () => window.removeEventListener('keydown', handler)
  }, [profileOpen, onCloseProfile])

  return (
    <div className="min-h-dvh bg-surface">
      {/* Desktop sidebar */}
      <aside className="fixed inset-y-0 left-0 z-30 hidden w-[264px] flex-col border-r border-line-subtle bg-[#0E1518] px-4 pb-5 pt-6 lg:flex">
        <div className="px-2">
          <BrandMark size={30} wordmarkClass="text-[21px]" />
        </div>

        <div className="mt-7">
          <ProfileCard
            profile={profile}
            username={username}
            semesterLabel={semesterLabel}
            onOpen={onOpenProfile}
          />
        </div>

        <nav className="mt-6 flex flex-col gap-1.5" aria-label="Primary">
          {NAV_ITEMS.map((item) => {
            const Icon = item.icon
            const active = tab === item.id
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => onTabChange(item.id)}
                aria-current={active ? 'page' : undefined}
                className={cx(
                  'flex min-h-[48px] items-center gap-3 rounded-2xl border px-3.5 text-[14.5px] font-bold transition',
                  active
                    ? 'border-accent/30 bg-accent/12 text-accent'
                    : 'border-transparent text-ink-variant hover:bg-white/[0.035] hover:text-ink',
                )}
              >
                <Icon size={20} />
                <span>{item.label}</span>
              </button>
            )
          })}
        </nav>

        <div className="mt-auto space-y-3">
          <div className="rounded-2xl border border-line-subtle bg-panel/60 p-3.5">
            <p className="text-[11.5px] leading-relaxed text-ink-variant">
              Your attendance, marks and assignments in one calm place.
            </p>
            <p className="mt-2 font-mono text-[10.5px] text-muted">v{APP_VERSION} · web preview</p>
          </div>
          <button
            type="button"
            onClick={onOpenSettings}
            className="flex min-h-[46px] w-full items-center gap-3 rounded-2xl border border-transparent px-3.5 text-[14px] font-bold text-ink-variant transition hover:bg-white/[0.035] hover:text-ink"
          >
            <SettingsIcon size={19} />
            <span>Settings</span>
          </button>
        </div>
      </aside>

      {/* Mobile / tablet top bar */}
      <header className="safe-top sticky top-0 z-30 border-b border-line-subtle bg-surface/90 backdrop-blur-md lg:hidden">
        <div className="mx-auto flex h-[58px] max-w-3xl items-center justify-between gap-3 px-4 sm:px-8">
          <button
            type="button"
            onClick={() => onTabChange('home')}
            aria-label="Go to Home"
            className="inline-flex items-center"
          >
            <BrandMark size={26} wordmarkClass="text-[19px]" />
          </button>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={onOpenSettings}
              className="icon-btn h-10 w-10"
              aria-label="Open settings"
            >
              <SettingsIcon size={19} />
            </button>
            <Avatar
              name={profile?.name || username}
              photo={profile?.photo}
              size={36}
              onClick={onOpenProfile}
              className="border-accent/45"
            />
          </div>
        </div>
      </header>

      {/* Content */}
      <div className="lg:pl-[264px]">
        <main className="mx-auto w-full max-w-[1080px] px-4 pb-[calc(106px+env(safe-area-inset-bottom))] pt-5 sm:px-8 lg:px-10 lg:pb-16 lg:pt-8">
          {children}
        </main>
      </div>

      {/* Mobile bottom tab bar */}
      <nav
        aria-label="Primary"
        className="safe-bottom fixed inset-x-0 bottom-0 z-40 border-t border-line-subtle bg-[#0E1518]/95 backdrop-blur-md lg:hidden"
      >
        <div className="safe-left safe-right mx-auto grid max-w-lg grid-cols-4 px-2">
          {NAV_ITEMS.map((item) => {
            const Icon = item.icon
            const active = tab === item.id
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => onTabChange(item.id)}
                aria-current={active ? 'page' : undefined}
                className={cx(
                  'relative flex min-h-[62px] flex-col items-center justify-center gap-1 rounded-2xl px-1 pb-1 pt-2 text-[11px] font-bold transition-colors',
                  active ? 'text-accent' : 'text-muted hover:text-ink-variant',
                )}
              >
                {active ? (
                  <span
                    aria-hidden="true"
                    className="absolute top-0 h-[3px] w-8 rounded-b-full bg-accent"
                  />
                ) : null}
                <span
                  className={cx(
                    'flex h-7 w-12 items-center justify-center rounded-full transition-colors',
                    active ? 'bg-accent/14' : 'bg-transparent',
                  )}
                >
                  <Icon size={21} />
                </span>
                <span className="leading-none">{item.label}</span>
              </button>
            )
          })}
        </div>
      </nav>

      {/* Profile menu sheet */}
      <Sheet open={profileOpen} onClose={onCloseProfile} title={null}>
        <div className="flex items-center gap-4">
          <Avatar name={profile?.name || username} photo={profile?.photo} size={56} />
          <div className="min-w-0">
            <p className="truncate font-display text-[21px] font-bold leading-tight tracking-[-0.02em] text-ink">
              {profile?.name || username}
            </p>
            {profile?.rollNumber ? (
              <p className="mt-1 font-mono text-[12px] text-ink-variant">{profile.rollNumber}</p>
            ) : null}
            <div className="mt-1.5 flex flex-wrap items-center gap-2">
              {branch ? <span className="text-[12px] text-ink-variant">{branch}</span> : null}
              {semesterLabel ? (
                <span className="rounded-full border border-accent/30 bg-accent/15 px-2 py-0.5 text-[10.5px] font-bold text-accent">
                  {semesterLabel}
                </span>
              ) : null}
            </div>
          </div>
        </div>

        <div className="mt-6 space-y-2.5">
          <button
            type="button"
            onClick={() => {
              onCloseProfile()
              onOpenSettings()
            }}
            className="flex min-h-[52px] w-full items-center gap-3 rounded-2xl border border-line bg-panel px-4 text-[14.5px] font-bold text-ink transition hover:border-accent/40"
          >
            <SettingsIcon size={19} className="text-ink-variant" />
            <span>Settings</span>
          </button>
          <button
            type="button"
            onClick={() => {
              onCloseProfile()
              onLogout()
            }}
            className="flex min-h-[52px] w-full items-center gap-3 rounded-2xl border border-danger/30 bg-danger/10 px-4 text-[14.5px] font-bold text-danger transition hover:bg-danger/15"
          >
            <LogoutIcon size={19} />
            <span>Log out</span>
          </button>
        </div>

        <div className="mt-5 flex items-center justify-center gap-2 text-[11.5px] text-muted">
          <Emblem size={16} />
          <span>
            AmriGO Web v{APP_VERSION} · {'Connected to AUMS'}
          </span>
        </div>
      </Sheet>
    </div>
  )
}
