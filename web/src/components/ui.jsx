import { useEffect, useId } from 'react'
import { createPortal } from 'react-dom'
import emblem from '../assets/amrigo-emblem.png'
import { initialsOf } from '../lib/format'
import { BookIcon, CloseIcon, LayersIcon } from './Icons'

export function cx(...parts) {
  return parts.filter(Boolean).join(' ')
}

/* ------------------------------------------------------------------ */
/* Brand bits                                                          */
/* ------------------------------------------------------------------ */

export function Emblem({ size = 28, className = '', alt = '' }) {
  return (
    <img
      src={emblem}
      width={size}
      height={size}
      alt={alt}
      draggable="false"
      className={cx('select-none object-contain', className)}
      style={{ width: size, height: size }}
    />
  )
}

export function BrandMark({ size = 28, wordmarkClass = 'text-[19px]' }) {
  return (
    <span className="inline-flex items-center gap-2">
      <Emblem size={size} />
      <span className={cx('font-display font-bold tracking-[-0.02em] text-ink', wordmarkClass)}>
        AmriGO
      </span>
    </span>
  )
}

export function Avatar({ name, photo = null, size = 40, className = '', onClick }) {
  const Tag = onClick ? 'button' : 'div'
  return (
    <Tag
      type={onClick ? 'button' : undefined}
      onClick={onClick}
      aria-label={onClick ? 'Open profile menu' : undefined}
      className={cx(
        'relative inline-flex shrink-0 items-center justify-center overflow-hidden rounded-full border border-accent/35 bg-gradient-to-br from-[#223a42] via-[#1a2c33] to-[#101a1e] font-display font-bold text-accent shadow-[inset_0_1px_0_rgba(255,255,255,0.08)]',
        onClick && 'transition hover:border-accent/70 active:scale-95',
        className,
      )}
      style={{ width: size, height: size, fontSize: Math.max(11, Math.round(size * 0.34)) }}
    >
      {photo ? (
        <img src={photo} alt={name || 'Student'} className="h-full w-full object-cover" />
      ) : (
        <span aria-hidden="true">{initialsOf(name)}</span>
      )}
    </Tag>
  )
}

/* ------------------------------------------------------------------ */
/* Form controls                                                       */
/* ------------------------------------------------------------------ */

export function Toggle({ checked, onChange, disabled = false, label }) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      aria-label={label}
      disabled={disabled}
      onClick={() => onChange(!checked)}
      className={cx(
        'relative inline-flex h-7 w-12 shrink-0 items-center rounded-full border transition-colors duration-200',
        checked
          ? 'border-accent bg-accent'
          : 'border-line bg-raised',
        disabled && 'opacity-50',
      )}
    >
      <span
        className={cx(
          'absolute top-1/2 block h-5 w-5 -translate-y-1/2 rounded-full shadow-sm transition-all duration-200',
          checked ? 'left-[22px] bg-accent-deep' : 'left-[3px] bg-ink-variant',
        )}
      />
    </button>
  )
}

export function SemesterBar({ options, selectedId, onSelect, label = 'SEMESTER', className = '' }) {
  if (!options?.length) return null
  return (
    <div className={cx('w-full', className)}>
      <p className="eyebrow mb-2 text-ink-variant">{label}</p>
      <div
        className="no-scrollbar -mx-1 flex gap-2 overflow-x-auto px-1 pb-1"
        role="tablist"
        aria-label="Select semester"
      >
        {options.map((option) => {
          const selected = option.id === selectedId
          return (
            <button
              key={option.id}
              type="button"
              role="tab"
              aria-selected={selected}
              onClick={() => onSelect(option.id)}
              className={cx(
                'inline-flex min-h-[40px] shrink-0 items-center whitespace-nowrap rounded-full border px-4 text-[13.5px] font-bold transition',
                selected
                  ? 'border-accent bg-accent text-accent-deep'
                  : 'border-line bg-panel text-ink-variant hover:border-accent/40 hover:text-ink',
              )}
            >
              {option.label}
            </button>
          )
        })}
      </div>
    </div>
  )
}

export function ModeSwitch({ options, value, onChange, ariaLabel }) {
  const activeIndex = Math.max(
    0,
    options.findIndex((o) => o.value === value),
  )
  return (
    <div
      className="mode-switch"
      role="tablist"
      aria-label={ariaLabel}
      style={{ gridTemplateColumns: `repeat(${options.length}, minmax(0, 1fr))` }}
    >
      <span
        aria-hidden="true"
        className="mode-switch-thumb"
        style={{
          width: `calc(${100 / options.length}% - 4px)`,
          transform: `translateX(${activeIndex * 100}%)`,
        }}
      />
      {options.map((option) => {
        const selected = option.value === value
        const Icon = option.icon
        return (
          <button
            key={option.value}
            type="button"
            role="tab"
            aria-selected={selected}
            onClick={() => onChange(option.value)}
            className={cx(
              'relative z-10 inline-flex min-h-[40px] items-center justify-center gap-1.5 rounded-full px-3 text-[13.5px] font-bold transition-colors duration-200',
              selected ? 'text-accent-deep' : 'text-ink-variant hover:text-ink',
            )}
          >
            {Icon ? <Icon size={16} /> : null}
            <span className="whitespace-nowrap">{option.label}</span>
          </button>
        )
      })}
    </div>
  )
}

/* ------------------------------------------------------------------ */
/* Ring & indicators                                                   */
/* ------------------------------------------------------------------ */

export function AttendanceRing({
  value = 0,
  size = 176,
  stroke = 12,
  color = '#A6CAD3',
  track = '#253338',
  showMinTick = true,
  children,
}) {
  const pct = Math.max(0, Math.min(100, value ?? 0))
  const radius = (size - stroke) / 2
  const cx0 = size / 2
  const cy0 = size / 2
  const circumference = 2 * Math.PI * radius
  const dash = (pct / 100) * circumference

  // 75% minimum tick mark across the ring
  const tickAngle = (75 / 100) * Math.PI * 2 - Math.PI / 2
  const rOuter = radius + stroke / 2 + 3
  const rInner = radius - stroke / 2 - 3
  const tick = {
    x1: cx0 + Math.cos(tickAngle) * rInner,
    y1: cy0 + Math.sin(tickAngle) * rInner,
    x2: cx0 + Math.cos(tickAngle) * rOuter,
    y2: cy0 + Math.sin(tickAngle) * rOuter,
  }

  return (
    <div className="relative shrink-0" style={{ width: size, height: size }}>
      <svg width={size} height={size} viewBox={`0 0 ${size} ${size}`} aria-hidden="true">
        <circle cx={cx0} cy={cy0} r={radius} fill="none" stroke={track} strokeWidth={stroke} />
        <circle
          cx={cx0}
          cy={cy0}
          r={radius}
          fill="none"
          stroke={color}
          strokeWidth={stroke}
          strokeLinecap="round"
          strokeDasharray={`${dash} ${circumference - dash}`}
          transform={`rotate(-90 ${cx0} ${cy0})`}
          style={{ transition: 'stroke-dasharray 700ms cubic-bezier(0.2, 0.8, 0.2, 1)' }}
        />
        {showMinTick ? (
          <line
            x1={tick.x1}
            y1={tick.y1}
            x2={tick.x2}
            y2={tick.y2}
            stroke="#899496"
            strokeWidth="1.6"
            strokeLinecap="round"
          />
        ) : null}
      </svg>
      <div className="absolute inset-0 flex flex-col items-center justify-center text-center">
        {children}
      </div>
    </div>
  )
}

export function Spinner({ size = 18, className = '' }) {
  return (
    <span
      role="status"
      aria-label="Loading"
      className={cx(
        'inline-block animate-spin-slow rounded-full border-2 border-current border-r-transparent',
        className,
      )}
      style={{ width: size, height: size }}
    />
  )
}

export function Dots({ className = '' }) {
  return (
    <span className={cx('inline-flex items-end gap-1', className)} aria-hidden="true">
      <span className="dot" />
      <span className="dot" />
      <span className="dot" />
    </span>
  )
}

export function Skeleton({ className = '', style }) {
  return <span aria-hidden="true" className={cx('skeleton block', className)} style={style} />
}

/* ------------------------------------------------------------------ */
/* Modals, sheets, toast                                               */
/* ------------------------------------------------------------------ */

function useDismiss(open, onClose, locked = false) {
  useEffect(() => {
    if (!open) return undefined
    const onKey = (event) => {
      if (event.key === 'Escape' && !locked) onClose?.()
    }
    document.addEventListener('keydown', onKey)
    const previous = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      document.removeEventListener('keydown', onKey)
      document.body.style.overflow = previous
    }
  }, [open, onClose, locked])
}

export function Sheet({ open, onClose, title, subtitle, children, locked = false }) {
  useDismiss(open, onClose, locked)
  if (!open) return null
  return createPortal(
    <div className="fixed inset-0 z-50 flex items-end justify-center sm:items-center sm:p-4">
      <button
        type="button"
        aria-label="Close"
        className="absolute inset-0 animate-fade-in cursor-default bg-black/65 backdrop-blur-[3px]"
        onClick={() => !locked && onClose?.()}
        tabIndex={-1}
      />
      <div
        role="dialog"
        aria-modal="true"
        aria-label={typeof title === 'string' ? title : undefined}
        className="animate-sheet-up relative max-h-[90dvh] w-full overflow-y-auto rounded-t-[28px] border border-line bg-raised px-5 pb-[calc(20px+env(safe-area-inset-bottom))] pt-3 shadow-float sm:max-w-md sm:rounded-[28px] sm:pb-6"
      >
        <div className="mx-auto mb-4 h-1 w-10 rounded-full bg-line sm:hidden" aria-hidden="true" />
        {title ? (
          <div className="mb-3 pr-8">
            <div className="flex items-start justify-between gap-3">
              <div>
                <h2 className="font-display text-[19px] font-bold leading-tight text-ink">{title}</h2>
                {subtitle ? <p className="mt-1 text-[13px] text-ink-variant">{subtitle}</p> : null}
              </div>
              <button
                type="button"
                onClick={() => !locked && onClose?.()}
                className="icon-btn -mr-1 -mt-1 h-9 w-9 shrink-0"
                aria-label="Close"
              >
                <CloseIcon size={18} />
              </button>
            </div>
          </div>
        ) : null}
        {children}
      </div>
    </div>,
    document.body,
  )
}

export function Dialog({ open, onClose, title, children, footer, locked = false, wide = false }) {
  useDismiss(open, onClose, locked)
  if (!open) return null
  return createPortal(
    <div className="fixed inset-0 z-[60] flex items-center justify-center p-4">
      <button
        type="button"
        aria-label="Close dialog"
        className="absolute inset-0 animate-fade-in cursor-default bg-black/70 backdrop-blur-[3px]"
        onClick={() => !locked && onClose?.()}
        tabIndex={-1}
      />
      <div
        role="alertdialog"
        aria-modal="true"
        aria-label={title}
        className={cx(
          'animate-rise relative max-h-[90dvh] w-full overflow-y-auto rounded-[26px] border border-line bg-raised p-5 shadow-float',
          wide ? 'sm:max-w-lg' : 'sm:max-w-sm',
        )}
      >
        {title ? (
          <h2 className="font-display text-[19px] font-bold leading-tight text-ink">{title}</h2>
        ) : null}
        <div className="mt-2 text-[13.5px] leading-relaxed text-ink-variant">{children}</div>
        {footer ? <div className="mt-5 flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">{footer}</div> : null}
      </div>
    </div>,
    document.body,
  )
}

export function Toast({ toast }) {
  if (!toast) return null
  return createPortal(
    <div
      role="status"
      aria-live="polite"
      className="pointer-events-none fixed inset-x-0 bottom-[calc(84px+env(safe-area-inset-bottom))] z-[70] flex justify-center px-4 lg:bottom-8 lg:justify-end lg:px-8"
    >
      <div className="animate-rise pointer-events-auto flex max-w-md items-start gap-2.5 rounded-2xl border border-line bg-raised px-4 py-3 text-[13px] leading-snug text-ink shadow-float">
        <span
          className={cx(
            'mt-1.5 h-2 w-2 shrink-0 rounded-full',
            toast.tone === 'danger' ? 'bg-danger' : toast.tone === 'warning' ? 'bg-warning' : 'bg-accent',
          )}
          aria-hidden="true"
        />
        <span>{toast.message}</span>
      </div>
    </div>,
    document.body,
  )
}

/* ------------------------------------------------------------------ */
/* Small cards, chips, file badges                                     */
/* ------------------------------------------------------------------ */

export function StatusChip({ status }) {
  const text = (status || '').trim() || 'Status unavailable'
  const submitted = /^submitted/i.test(text)
  const draft = /draft/i.test(text)
  const tone = submitted
    ? 'border-accent/40 bg-accent/15 text-accent'
    : draft
      ? 'border-warning/40 bg-warning/15 text-warning'
      : 'border-line bg-surface text-ink-variant'
  return (
    <span
      className={cx(
        'inline-flex max-w-full items-center truncate rounded-full border px-2.5 py-1 text-[11.5px] font-bold leading-none',
        tone,
      )}
    >
      {text}
    </span>
  )
}

const FILE_KINDS = {
  png: ['IMG', '#B9A7E8'], jpg: ['IMG', '#B9A7E8'], jpeg: ['IMG', '#B9A7E8'], webp: ['IMG', '#B9A7E8'],
  gif: ['IMG', '#B9A7E8'], svg: ['IMG', '#B9A7E8'], bmp: ['IMG', '#B9A7E8'], heic: ['IMG', '#B9A7E8'],
  pdf: ['PDF', '#F28B82'],
  doc: ['DOC', '#8FB8FF'], docx: ['DOC', '#8FB8FF'], odt: ['DOC', '#8FB8FF'], rtf: ['DOC', '#8FB8FF'],
  ppt: ['PPT', '#E8C476'], pptx: ['PPT', '#E8C476'], odp: ['PPT', '#E8C476'],
  xls: ['XLS', '#A3D9A5'], xlsx: ['XLS', '#A3D9A5'], csv: ['XLS', '#A3D9A5'], tsv: ['XLS', '#A3D9A5'],
  zip: ['ZIP', '#D9B391'], rar: ['ZIP', '#D9B391'], '7z': ['ZIP', '#D9B391'], tar: ['ZIP', '#D9B391'], gz: ['ZIP', '#D9B391'],
  txt: ['TXT', '#A6CAD3'], md: ['TXT', '#A6CAD3'], html: ['TXT', '#A6CAD3'], css: ['TXT', '#A6CAD3'],
  js: ['TXT', '#A6CAD3'], ts: ['TXT', '#A6CAD3'], json: ['TXT', '#A6CAD3'], xml: ['TXT', '#A6CAD3'],
  java: ['TXT', '#A6CAD3'], py: ['TXT', '#A6CAD3'], c: ['TXT', '#A6CAD3'], cpp: ['TXT', '#A6CAD3'],
  sh: ['TXT', '#A6CAD3'], sql: ['TXT', '#A6CAD3'], yml: ['TXT', '#A6CAD3'], yaml: ['TXT', '#A6CAD3'],
}

export function fileKind(name = '') {
  const ext = name.toLowerCase().split('.').pop()
  return FILE_KINDS[ext] || ['FILE', '#899496']
}

export function FileBadge({ name, size = 28 }) {
  const [label, color] = fileKind(name)
  return (
    <span
      aria-hidden="true"
      className="inline-flex shrink-0 items-center justify-center rounded-[7px] border font-bold leading-none"
      style={{
        width: size,
        height: size,
        color,
        backgroundColor: `${color}24`,
        borderColor: `${color}6b`,
        fontSize: label === 'FILE' ? size * 0.24 : size * 0.31,
      }}
    >
      {label}
    </span>
  )
}

export function EmptyState({ icon: Icon = BookIcon, title, body, action }) {
  return (
    <div className="flex flex-col items-center px-4 py-8 text-center">
      <span className="mb-4 inline-flex h-14 w-14 items-center justify-center rounded-2xl border border-line bg-panel text-ink-variant">
        <Icon size={24} />
      </span>
      <h3 className="font-display text-[18px] font-bold text-ink">{title}</h3>
      {body ? <p className="mt-2 max-w-sm text-[14px] leading-relaxed text-ink-variant">{body}</p> : null}
      {action ? <div className="mt-5">{action}</div> : null}
    </div>
  )
}

export function SgpaMetaRow({ courses, credits, compact = false }) {
  return (
    <div className={cx('flex flex-wrap items-center', compact ? 'gap-x-4 gap-y-1' : 'gap-x-6 gap-y-1')}>
      <span className="inline-flex items-center gap-1.5">
        <BookIcon size={compact ? 13 : 17} className="text-ink-variant" />
        <span className={cx('font-bold text-ink', compact ? 'text-[12px]' : 'text-[15px]')}>{courses}</span>
        <span className={cx('text-ink-variant', compact ? 'text-[10.5px]' : 'text-[13px]')}>
          {courses === 1 ? 'Course' : 'Courses'}
        </span>
      </span>
      <span className="inline-flex items-center gap-1.5">
        <LayersIcon size={compact ? 13 : 17} className="text-ink-variant" />
        <span className={cx('font-bold text-ink', compact ? 'text-[12px]' : 'text-[15px]')}>{credits}</span>
        <span className={cx('text-ink-variant', compact ? 'text-[10.5px]' : 'text-[13px]')}>
          {credits === 1 ? 'Credit' : 'Credits'}
        </span>
      </span>
    </div>
  )
}

/** Inline error / info banner used by forms and cards. */
export function InlineNote({ tone = 'info', icon: Icon = null, children, className = '' }) {
  const tones = {
    info: 'border-line bg-panel text-ink-variant',
    accent: 'border-accent/30 bg-accent/10 text-accent',
    warning: 'border-warning/35 bg-warning/10 text-warning',
    danger: 'border-danger/35 bg-danger/10 text-danger',
    error: 'border-error/40 bg-error/10 text-error',
  }
  return (
    <div
      className={cx('flex items-start gap-2.5 rounded-2xl border px-3.5 py-3 text-[12.5px] leading-relaxed', tones[tone], className)}
    >
      {Icon ? <Icon size={16} className="mt-0.5 shrink-0" /> : null}
      <div className="min-w-0 flex-1">{children}</div>
    </div>
  )
}
