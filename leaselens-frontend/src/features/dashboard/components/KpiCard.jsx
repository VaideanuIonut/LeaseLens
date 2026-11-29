import { Building2, UsersRound } from 'lucide-react'

const integerFormatter = new Intl.NumberFormat('en-US', { maximumFractionDigits: 0 })
const currencyFormatter = new Intl.NumberFormat('en-US', {
  style: 'currency',
  currency: 'USD',
  maximumFractionDigits: 0,
})

function formatNumber(value, formatter = integerFormatter) {
  return Number.isFinite(value) ? formatter.format(value) : '—'
}

function Sparkline({ values }) {
  const validValues = values.filter(Number.isFinite)
  if (validValues.length < 2) return null

  const min = Math.min(...validValues)
  const max = Math.max(...validValues)
  const range = max - min || 1
  const points = validValues.map((value, index) => {
    const x = (index / (validValues.length - 1)) * 220
    const y = 34 - ((value - min) / range) * 22
    return `${x},${y}`
  })
  const line = points.join(' ')
  const fill = `0,42 ${line} 220,42`

  return (
    <svg className="kpi-sparkline" viewBox="0 0 220 42" preserveAspectRatio="none" aria-hidden="true">
      <defs>
        <linearGradient id="rentSpark" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stopColor="#0D9488" stopOpacity="0.14" />
          <stop offset="100%" stopColor="#0D9488" stopOpacity="0" />
        </linearGradient>
      </defs>
      <polygon points={fill} fill="url(#rentSpark)" />
      <polyline points={line} fill="none" stroke="#CBD5E1" strokeWidth="1.5" />
    </svg>
  )
}

function KpiCard({ variant, data, loading }) {
  if (variant === 'occupancy') {
    const occupancy = Number.isFinite(data?.occupancyRate)
      ? `${data.occupancyRate.toFixed(2)}%`
      : '—'

    return (
      <article className="kpi-card occupancy-card">
        <span className="kpi-label occupancy-label">OCCUPANCY RATE</span>
        <strong className="kpi-value occupancy-value tabular">{occupancy}</strong>
        <span className="occupancy-subtext">5-year avg unit occupancy</span>
      </article>
    )
  }

  const content = {
    properties: {
      label: 'TOTAL PROPERTIES',
      value: formatNumber(data?.totalProperties),
      subtext: loading ? 'Loading…' : `${formatNumber(data?.activeProperties)} currently active`,
      icon: Building2,
    },
    tenants: {
      label: 'ACTIVE TENANTS',
      value: formatNumber(data?.activeTenants),
      subtext: loading ? 'Loading…' : `+${formatNumber(data?.newTenantsThisMonth)} this month`,
      icon: UsersRound,
    },
    rent: {
      label: 'AVG. MONTHLY COLLECTED RENT (12M)',
      value: formatNumber(data?.avgMonthlyCollectedRent, currencyFormatter),
      subtext: null,
      icon: null,
    },
  }[variant]
  const Icon = content.icon
  const rentTrend = Array.isArray(data?.monthlyRentTrend)
    ? data.monthlyRentTrend.map((item) => item?.collectedRent).filter(Number.isFinite)
    : []

  return (
    <article className={`kpi-card${loading ? ' is-loading' : ''}`}>
      <span className="kpi-label">{content.label}</span>
      {Icon && (
        <span className="kpi-icon" aria-hidden="true"><Icon size={17} strokeWidth={1.7} /></span>
      )}
      <strong className="kpi-value tabular">{content.value}</strong>
      {content.subtext && (
        variant === 'tenants'
          ? <span className="kpi-pill">{content.subtext}</span>
          : <span className="kpi-subtext">{content.subtext}</span>
      )}
      {variant === 'rent' && <Sparkline values={rentTrend} />}
    </article>
  )
}

export default KpiCard
