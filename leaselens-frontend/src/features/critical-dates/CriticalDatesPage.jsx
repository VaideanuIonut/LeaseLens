import { useEffect, useRef, useState } from 'react'
import {
  CalendarDays,
  DoorOpen,
  RotateCw,
  Search,
  TrendingUp,
  TriangleAlert,
  X,
} from 'lucide-react'
import AppShell from '../dashboard/components/AppShell'
import './CriticalDatesPage.css'

const TIMEFRAMES = [
  { label: 'Next 7 Days', value: '7' },
  { label: 'Next 14 Days', value: '14' },
  { label: 'Next 30 Days', value: '30' },
  { label: 'Next 60 Days', value: '60' },
  { label: 'Next 90 Days', value: '90' },
  { label: 'Over 90 Days', value: 'over90' },
]

const isWithinTimeframe = (days, timeframe) => (
  timeframe === 'over90' ? days > 90 : days <= Number(timeframe)
)

const KPI_CATEGORIES = [
  {
    label: 'Lease Expiries',
    eventType: 'Lease Expiry',
    sampleEvent: 'Expiry',
    segmentType: 'expiry',
    Icon: CalendarDays,
    variant: 'expiry',
    description: 'Expiring leases with no renewal approved or notice/booking for the next 3 months (past or declined).',
    counts: { 7: 5, 14: 11, 30: 18, 60: 26, 90: 34, over90: 48 },
  },
  {
    label: 'Indexations Due',
    eventType: 'Indexation Due',
    sampleEvent: 'Indexation',
    segmentType: 'indexation',
    Icon: TrendingUp,
    variant: 'indexation',
    description: 'Upcoming rent indexation dates so managers can notify tenants ahead of time.',
    counts: { 7: 6, 14: 14, 30: 27, 60: 42, 90: 58, over90: 72 },
  },
  {
    label: 'Renewal Deadlines',
    eventType: 'Renewal Deadline',
    sampleEvent: 'Renewal',
    segmentType: 'renewal',
    Icon: RotateCw,
    variant: 'renewal',
    description: 'Leases nearing their renewal clause deadline, showing the cutoff to exercise the option.',
    counts: { 7: 2, 14: 6, 30: 11, 60: 17, 90: 23, over90: 30 },
  },
  {
    label: 'Break Deadlines',
    eventType: 'Break Deadline',
    sampleEvent: 'Break',
    segmentType: 'break',
    Icon: DoorOpen,
    variant: 'break',
    description: 'Cutoffs to exercise a break clause; helps verify tenant satisfaction and readiness.',
    counts: { 7: 2, 14: 4, 30: 7, 60: 11, 90: 15, over90: 20 },
  },
  {
    label: 'Rent Arrears',
    eventType: 'Rent Arrears',
    sampleEvent: 'Arrears',
    segmentType: 'arrears',
    Icon: TriangleAlert,
    variant: 'arrears',
    description: 'Cure deadlines for overdue rent to warn tenants before enforcement actions.',
    counts: { 7: 3, 14: 5, 30: 7, 60: 10, 90: 12, over90: 15 },
  },
]

const PROPERTY_DEADLINES = [
  { name: 'Harbor Plaza', tenant: 'Veloce Freight Corp', event: 'Expiry', days: 9, rent: 142500, color: 'teal' },
  { name: 'Apex Tower', tenant: 'Cobalt Clinical Services', event: 'Indexation', days: 11, rent: 88400, color: 'slate' },
  { name: 'Midtown Center', tenant: 'Kestrel BioLabs', event: 'Renewal', days: 13, rent: 68200, color: 'teal' },
  { name: 'Northgate Hub', tenant: 'Alder Creek Logistics', event: 'Break', days: 12, rent: 54900, color: 'slate' },
  { name: 'Bayside Medical', tenant: 'Oakwell Systems Corp', event: 'Arrears', days: 14, rent: 42600, color: 'teal' },
  { name: 'Cedar Point Offices', tenant: 'Sterling Manufacturing', event: 'Renewal', days: 10, rent: 36200, color: 'slate' },
  { name: 'Riverside Exchange', tenant: 'Meridian Retail Group', event: 'Indexation', days: 15, rent: 32800, color: 'teal' },
]

const PROPERTY_FILTER_OPTIONS = [
  { value: 'Harbor Plaza', label: 'Harbor Plaza Retail' },
  { value: 'Apex Tower', label: 'Apex Tower' },
  { value: 'Midtown Center', label: 'Midtown Commerce Center' },
  { value: 'Northgate Hub', label: 'Northgate Logistics Hub' },
  { value: 'Bayside Medical', label: 'Bayside Medical Pavilion' },
  { value: 'Cedar Point Offices', label: 'Cedar Point Offices' },
  { value: 'Riverside Exchange', label: 'Riverside Exchange' },
]

const TENANT_DEADLINES = [
  {
    name: 'Veloce Freight Corp',
    total: 6,
    segments: [{ type: 'indexation', span: 3, days: 11 }, { type: 'break', span: 2, days: 12 }, { type: 'expiry', span: 1, days: 9 }],
  },
  {
    name: 'Cobalt Clinical Services',
    total: 5,
    segments: [{ type: 'indexation', span: 2, days: 11 }, { type: 'renewal', span: 2, days: 13 }, { type: 'arrears', span: 1, days: 14 }],
  },
  {
    name: 'Sterling Manufacturing',
    total: 4,
    segments: [{ type: 'indexation', span: 2, days: 13 }, { type: 'break', span: 1, days: 12 }, { type: 'renewal', span: 1, days: 10 }],
  },
  {
    name: 'Kestrel BioLabs',
    total: 3,
    segments: [{ type: 'renewal', span: 2, days: 13 }, { type: 'expiry', span: 1, days: 14 }],
  },
  {
    name: 'Oakwell Systems Corp',
    total: 3,
    segments: [{ type: 'indexation', span: 1, days: 11 }, { type: 'arrears', span: 2, days: 14 }],
  },
  {
    name: 'Meridian Retail Group',
    total: 3,
    segments: [{ type: 'indexation', span: 2, days: 15 }, { type: 'expiry', span: 1, days: 14 }],
  },
  {
    name: 'Alder Creek Logistics',
    total: 2,
    segments: [{ type: 'break', span: 1, days: 12 }, { type: 'arrears', span: 1, days: 14 }],
  },
]

const HORIZONS = [
  { label: '0–7 days', count: 18, color: '#BE123C' },
  { label: '8–14 days', count: 22, color: '#D97706' },
  { label: '15–30 days', count: 30, color: '#0D9488' },
  { label: '31–90 days', count: 72, color: '#475569' },
  { label: '90+ days', count: 48, color: '#94A3B8' },
]

const HORIZON_TOTAL = HORIZONS.reduce((total, horizon) => total + horizon.count, 0)
const DONUT_CIRCUMFERENCE = 2 * Math.PI * 50
const HORIZON_SEGMENTS = HORIZONS.reduce((segments, horizon) => {
  const dashLength = (horizon.count / HORIZON_TOTAL) * DONUT_CIRCUMFERENCE
  const dashOffset = segments.length ? segments[segments.length - 1].dashOffset + segments[segments.length - 1].dashLength : 0
  return [...segments, { ...horizon, dashLength, dashOffset }]
}, [])

function KpiCard({ category, counts, timeframe, onOpen }) {
  return (
    <button
      type="button"
      className={`critical-kpi-card kpi-flip-card critical-kpi-${category.variant}`}
      aria-label={`${category.label}: click for details or hover for a description`}
      onClick={(event) => onOpen(category, event.currentTarget)}
    >
      <span className="critical-kpi-inner kpi-flip-inner">
        <span className="critical-kpi-face critical-kpi-front">
          <span className="critical-kpi-heading">
            <category.Icon size={15} strokeWidth={2} aria-hidden="true" />
            <span>{category.label}</span>
          </span>
          <span
            className="critical-kpi-count kpi-count tabular"
            data-count-7={counts[7]}
            data-count-14={counts[14]}
            data-count-30={counts[30]}
            data-count-60={counts[60]}
            data-count-90={counts[90]}
            data-count-over90={counts.over90}
          >
            {counts[timeframe]}
          </span>
        </span>
        <span className="critical-kpi-face critical-kpi-back" aria-hidden="true">
          <strong>{category.label}</strong>
          <span>{category.description}</span>
          <small>Click to view details</small>
        </span>
      </span>
    </button>
  )
}

function RevenuePropertiesChart({ properties, timeframe }) {
  const totalRent = properties.reduce((total, property) => total + property.rent, 0)
  const timeframeText = timeframe === 'over90' ? 'over 90 days' : `next ${timeframe} days`

  return (
    <article className="critical-chart-card">
      <header className="critical-chart-heading">
        <h2>High-Revenue Properties with Upcoming Critical Dates</h2>
        <p>Deadlines in {timeframeText} ranked by rent-roll revenue</p>
      </header>
      <div className="property-chart-wrap">
        <svg
          viewBox="0 0 460 204"
          preserveAspectRatio="xMinYMid meet"
          role="img"
          aria-label="Horizontal bar chart of high-revenue properties with upcoming critical dates"
        >
          <defs>
            <linearGradient id="critical-property-teal" x1="0" y1="0" x2="1" y2="0">
              <stop offset="0%" stopColor="#0D9488" />
              <stop offset="100%" stopColor="#14B8A6" />
            </linearGradient>
            <linearGradient id="critical-property-slate" x1="0" y1="0" x2="1" y2="0">
              <stop offset="0%" stopColor="#1E293B" />
              <stop offset="100%" stopColor="#475569" />
            </linearGradient>
          </defs>
          {[132, 228, 324, 420].map((x, index) => (
            <line
              key={x}
              x1={x}
              y1="7"
              x2={x}
              y2="191"
              stroke={index === 0 ? '#CBD5E1' : '#E2E8F0'}
              strokeDasharray={index === 0 ? undefined : '3 3'}
            />
          ))}
          <line x1="132" y1="191" x2="420" y2="191" stroke="#94A3B8" />
          {properties.map((property, index) => {
            const y = 9 + index * 25.5
            const width = (property.rent / 150000) * 288
            return (
              <g key={property.name}>
                <text x="4" y={y + 8} fill="#1E293B" fontSize="11" fontWeight="600">{property.name}</text>
                <text x="4" y={y + 19} fill="#64748B" fontSize="9.5">
                  {property.event} · {property.days}d
                </text>
                <rect
                  x="132"
                  y={y + 4}
                  width={width}
                  height="10"
                  rx="5"
                  fill={`url(#critical-property-${property.color})`}
                />
                <text x={132 + width + 6} y={y + 12} fill="#1E293B" fontSize="10.5" fontWeight="600">
                  ${(property.rent / 1000).toFixed(1)}K
                </text>
              </g>
            )
          })}
          {[0, 50, 100, 150].map((value, index) => (
            <text key={value} x={132 + index * 96} y="201" fill="#64748B" fontSize="9" textAnchor="middle">
              {value === 0 ? '$0' : `$${value}K`}
            </text>
          ))}
        </svg>
      </div>
      <footer className="critical-chart-footer">
        <span>Top {properties.length} Exposure</span>
        <strong>${(totalRent / 1000).toFixed(1)}K/mo</strong>
      </footer>
    </article>
  )
}

function TenantDeadlinesChart({ tenants }) {
  const totalUpcoming = tenants.reduce((total, tenant) => total + tenant.total, 0)

  return (
    <article className="critical-chart-card">
      <header className="critical-chart-heading">
        <h2>Top Tenants by Upcoming Critical Dates</h2>
        <p>Upcoming deadline count across active leases</p>
        <div className="tenant-chart-legend" aria-label="Deadline types">
          {[
            ['indexation', 'Indexation'],
            ['break', 'Break'],
            ['renewal', 'Renewal'],
            ['expiry', 'Expiry'],
            ['arrears', 'Arrears'],
          ].map(([type, label]) => (
            <span key={type}><i className={`tenant-legend-dot ${type}`} />{label}</span>
          ))}
        </div>
      </header>
      <div className="tenant-chart-rows">
        {tenants.map((tenant) => (
          <div className="tenant-chart-row" key={tenant.name}>
            <div className="tenant-chart-label">
              <span>{tenant.name}</span>
              <strong>{tenant.total} deadlines</strong>
            </div>
            <div className="tenant-chart-bar" aria-label={`${tenant.total} upcoming deadlines`}>
              {tenant.segments.map((segment, index) => (
                <span
                  className={`tenant-segment ${segment.type}`}
                  key={`${segment.type}-${index}`}
                  style={{ gridColumn: `span ${segment.span}` }}
                />
              ))}
            </div>
          </div>
        ))}
      </div>
      <footer className="critical-chart-footer">
        <span>Top {tenants.length} Tenants</span>
        <strong>{totalUpcoming} upcoming events</strong>
      </footer>
    </article>
  )
}

function HorizonChart() {
  return (
    <article className="critical-chart-card">
      <header className="critical-chart-heading">
        <h2>Critical Dates by Horizon</h2>
        <p>All upcoming deadlines across horizons (ignores days filter)</p>
      </header>
      <div className="horizon-chart-content">
        <div className="horizon-donut">
          <svg viewBox="0 0 140 140" role="img" aria-label="Donut chart of critical dates grouped into five time horizons">
            <g transform="rotate(-90 70 70)">
              {HORIZON_SEGMENTS.map((horizon) => (
                <circle
                  key={horizon.label}
                  cx="70"
                  cy="70"
                  r="50"
                  fill="none"
                  stroke={horizon.color}
                  strokeWidth="22"
                  strokeDasharray={`${horizon.dashLength} ${DONUT_CIRCUMFERENCE}`}
                  strokeDashoffset={-horizon.dashOffset}
                />
              ))}
            </g>
          </svg>
          <div className="horizon-donut-center">
            <strong>{HORIZON_TOTAL}</strong>
            <span>Total</span>
          </div>
        </div>
        <div className="horizon-legend">
          {HORIZONS.map((horizon) => (
            <div className="horizon-legend-row" key={horizon.label}>
              <span><i style={{ backgroundColor: horizon.color }} />{horizon.label}</span>
              <strong>{horizon.count}</strong>
            </div>
          ))}
        </div>
      </div>
      <footer className="critical-chart-footer">
        <span>Immediate Window (0–14d)</span>
        <strong>40 dates</strong>
      </footer>
    </article>
  )
}

function CriticalDatesPage() {
  const [searchText, setSearchText] = useState('')
  const [property, setProperty] = useState('all')
  const [tenantFilter, setTenantFilter] = useState('all')
  const [timeframe, setTimeframe] = useState('14')
  const [isModalOpen, setIsModalOpen] = useState(false)
  const [selectedCategory, setSelectedCategory] = useState(KPI_CATEGORIES[0])
  const closeButtonRef = useRef(null)
  const lastTriggerRef = useRef(null)
  const normalizedSearch = searchText.trim().toLowerCase()
  const matchesSearch = (...values) => (
    !normalizedSearch
    || values.some((value) => String(value ?? '').toLowerCase().includes(normalizedSearch))
  )
  const selectedPropertyDeadline = property === 'all'
    ? null
    : PROPERTY_DEADLINES.find((item) => item.name === property)
  const propertyTenantNames = property === 'all'
    ? null
    : new Set(selectedPropertyDeadline ? [selectedPropertyDeadline.tenant] : [])
  const getSearchablePropertyValues = (item) => {
    const filterLabel = PROPERTY_FILTER_OPTIONS.find((option) => option.value === item.name)?.label
    const category = KPI_CATEGORIES.find((candidate) => candidate.sampleEvent === item.event)
    return [item.name, filterLabel, item.tenant, item.event, category?.label, category?.eventType]
  }
  const getSearchableSegmentValues = (segment) => {
    const category = KPI_CATEGORIES.find((candidate) => candidate.segmentType === segment.type)
    return [segment.type, category?.label, category?.eventType, category?.sampleEvent]
  }
  const getFilteredProperties = (activeTimeframe, { respectProperty = true } = {}) => PROPERTY_DEADLINES.filter((item) => {
    const propertyFilterMatches = !respectProperty || property === 'all' || item.name === property
    const tenantFilterMatches = tenantFilter === 'all' || item.tenant === tenantFilter
    return propertyFilterMatches
      && tenantFilterMatches
      && isWithinTimeframe(item.days, activeTimeframe)
      && matchesSearch(...getSearchablePropertyValues(item))
  })
  const getFilteredTenants = (activeTimeframe, { respectTenant = true, forKpi = false } = {}) => TENANT_DEADLINES
    .filter((tenant) => !respectTenant || tenantFilter === 'all' || tenant.name === tenantFilter)
    .filter((tenant) => propertyTenantNames === null || propertyTenantNames.has(tenant.name))
    .map((tenant) => {
      const associatedProperty = PROPERTY_DEADLINES.find((item) => item.tenant === tenant.name)
      const tenantMatchesSearch = matchesSearch(tenant.name)
      const propertyMatchesSearch = Boolean(
        associatedProperty && matchesSearch(...getSearchablePropertyValues(associatedProperty).slice(0, 2)),
      )
      const matchesSearchFilter = (segment) => {
        if (!normalizedSearch || tenantMatchesSearch) return true
        if (propertyMatchesSearch) {
          return !forKpi || segment.type === associatedProperty.event.toLowerCase()
        }
        return matchesSearch(...getSearchableSegmentValues(segment))
      }
      const segments = tenant.segments.filter((segment) => (
        (property === 'all' || (
          associatedProperty?.name === property
          && segment.type === associatedProperty.event.toLowerCase()
        ))
        && isWithinTimeframe(segment.days, activeTimeframe)
        && matchesSearchFilter(segment)
      ))
      return {
        ...tenant,
        segments,
        total: segments.reduce((total, segment) => total + segment.span, 0),
      }
    })
    .filter((tenant) => tenant.total > 0)
  const getKpiCount = (category, activeTimeframe) => {
    if (!normalizedSearch && property === 'all' && tenantFilter === 'all') {
      return category.counts[activeTimeframe]
    }
    return getFilteredTenants(activeTimeframe, { forKpi: true }).reduce((total, tenant) => (
      total + tenant.segments
        .filter((segment) => segment.type === category.segmentType)
        .reduce((segmentTotal, segment) => segmentTotal + segment.span, 0)
    ), 0)
  }
  const filteredProperties = getFilteredProperties(timeframe, { respectProperty: false })
  const filteredTenants = getFilteredTenants(timeframe, { respectTenant: false })
  const sampleItems = PROPERTY_DEADLINES.filter((item) => (
    item.event === selectedCategory.sampleEvent
    && (property === 'all' || item.name === property)
    && (tenantFilter === 'all' || item.tenant === tenantFilter)
  ))
  const activeCategoryCount = getKpiCount(selectedCategory, timeframe)
  const activeTimeframe = TIMEFRAMES.find((option) => option.value === timeframe).label

  const closeModal = () => {
    setIsModalOpen(false)
    window.setTimeout(() => lastTriggerRef.current?.focus(), 0)
  }

  const openModal = (category, trigger) => {
    setSelectedCategory(category)
    lastTriggerRef.current = trigger
    setIsModalOpen(true)
  }

  useEffect(() => {
    if (!isModalOpen) return undefined

    closeButtonRef.current?.focus()
    const handleKeyDown = (event) => {
      if (event.key === 'Escape') closeModal()
    }
    document.addEventListener('keydown', handleKeyDown)
    return () => document.removeEventListener('keydown', handleKeyDown)
  }, [isModalOpen])

  const resetFilters = () => {
    setSearchText('')
    setProperty('all')
    setTenantFilter('all')
    setTimeframe('14')
  }

  const updateTimeframeCounts = (value) => setTimeframe(value)

  return (
    <AppShell>
      <main className="critical-dates-main">
        <header className="critical-dates-page-header">
          <h1>Critical Dates</h1>
        </header>

        <section className="critical-dates-filter-bar" aria-label="Deadline filters">
          <label className="critical-search">
            <Search size={15} aria-hidden="true" />
            <input
              type="search"
              value={searchText}
              onChange={(event) => setSearchText(event.target.value)}
              placeholder="Search property, tenant, or event..."
              aria-label="Search property, tenant, or event"
            />
          </label>
          <div className="critical-filter-controls">
            <select aria-label="Property" value={property} onChange={(event) => setProperty(event.target.value)}>
              <option value="all">All Properties</option>
              {PROPERTY_FILTER_OPTIONS.map((option) => (
                <option key={option.value} value={option.value}>{option.label}</option>
              ))}
            </select>
            <select aria-label="Tenant" value={tenantFilter} onChange={(event) => setTenantFilter(event.target.value)}>
              <option value="all">All Tenants</option>
              {TENANT_DEADLINES.map((tenant) => (
                <option key={tenant.name} value={tenant.name}>{tenant.name}</option>
              ))}
            </select>
            <select
              className="critical-timeframe-select"
              aria-label="Timeframe"
              value={timeframe}
              onChange={(event) => updateTimeframeCounts(event.target.value)}
            >
              {TIMEFRAMES.map((option) => (
                <option key={option.value} value={option.value}>{option.label}</option>
              ))}
            </select>
            <button type="button" className="critical-reset-button" onClick={resetFilters}>Reset</button>
          </div>
        </section>

        <section className="critical-kpi-grid" aria-label="Critical date summary cards">
          {KPI_CATEGORIES.map((category) => (
            <KpiCard
              category={category}
              counts={Object.fromEntries(TIMEFRAMES.map(({ value }) => (
                [value, getKpiCount(category, value)]
              )))}
              timeframe={timeframe}
              onOpen={openModal}
              key={category.eventType}
            />
          ))}
        </section>

        <section className="critical-chart-grid" aria-label="Critical date analytics">
          <RevenuePropertiesChart properties={filteredProperties} timeframe={timeframe} />
          <TenantDeadlinesChart tenants={filteredTenants} />
          <HorizonChart />
        </section>
      </main>

      {isModalOpen && (
        <div
          className="critical-modal-backdrop"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget) closeModal()
          }}
        >
          <section
            className="critical-deadline-modal"
            role="dialog"
            aria-modal="true"
            aria-labelledby="critical-modal-title"
          >
            <header className="critical-modal-header">
              <h2 id="critical-modal-title">{selectedCategory.label}</h2>
              <button
                ref={closeButtonRef}
                type="button"
                className="critical-modal-close"
                aria-label="Close modal"
                onClick={closeModal}
              >
                <X size={17} />
              </button>
            </header>
            <div className="critical-modal-summary">
              <div className="critical-modal-metrics">
                <div className="critical-modal-metric">
                  <span>Upcoming count</span>
                  <strong>{activeCategoryCount}</strong>
                </div>
                <div className="critical-modal-metric">
                  <span>Active timeframe</span>
                  <strong>{activeTimeframe}</strong>
                </div>
              </div>
              <section className="critical-modal-upcoming" aria-labelledby="critical-modal-upcoming-title">
                <h3 id="critical-modal-upcoming-title">Sample upcoming items</h3>
                {sampleItems.length > 0 ? (
                  <ul>
                    {sampleItems.map((item) => (
                      <li key={item.name}>
                        <span className="critical-modal-item-details">
                          <strong>{item.name}</strong>
                          <span>{item.event} · Due in {item.days} days</span>
                        </span>
                        <strong>${(item.rent / 1000).toFixed(1)}K/mo</strong>
                      </li>
                    ))}
                  </ul>
                ) : (
                  <p className="critical-modal-empty">No sample items match these filters.</p>
                )}
              </section>
              <div className="critical-modal-actions">
                <button type="button" className="critical-modal-cancel" onClick={closeModal}>Close</button>
              </div>
            </div>
          </section>
        </div>
      )}
    </AppShell>
  )
}

export default CriticalDatesPage
