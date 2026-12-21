import { useEffect, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import { useNavigate } from 'react-router-dom'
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
import { fetchCriticalDates } from './services/criticalDatesService'
import './CriticalDatesPage.css'

const TIMEFRAMES = [
  { label: 'Next 7 Days', value: '7' },
  { label: 'Next 14 Days', value: '14' },
  { label: 'Next 30 Days', value: '30' },
  { label: 'Next 60 Days', value: '60' },
  { label: 'Next 90 Days', value: '90' },
  { label: 'Over 90 Days', value: 'over90' },
]

const KPI_CATEGORIES = [
  {
    label: 'Lease Expiries',
    key: 'expiry',
    Icon: CalendarDays,
    variant: 'expiry',
    description: 'Upcoming lease end dates without an approved renewal or a future lease for the same unit.',
  },
  {
    label: 'Indexations Due',
    key: 'indexation',
    Icon: TrendingUp,
    variant: 'indexation',
    description: 'Upcoming rent indexation dates so managers can notify tenants ahead of time.',
  },
  {
    label: 'Renewal Deadlines',
    key: 'renewal',
    Icon: RotateCw,
    variant: 'renewal',
    description: 'Leases nearing their renewal clause deadline, showing the cutoff to exercise the option.',
  },
  {
    label: 'Break Deadlines',
    key: 'break',
    Icon: DoorOpen,
    variant: 'break',
    description: 'Cutoffs to exercise a break clause; helps verify tenant satisfaction and readiness.',
  },
  {
    label: 'Rent Arrears',
    key: 'arrears',
    Icon: TriangleAlert,
    variant: 'arrears',
    description: 'Cure deadlines for overdue rent to warn tenants before enforcement actions.',
  },
]

const DONUT_CIRCUMFERENCE = 2 * Math.PI * 50
const HORIZON_COLORS = {
  '0-7': '#BE123C',
  '8-14': '#D97706',
  '15-30': '#0D9488',
  '31-90': '#475569',
  '90+': '#94A3B8',
}

const TENANT_EVENT_TYPES = [
  ['expiry', 'Expiry'],
  ['indexation', 'Indexation'],
  ['renewal', 'Renewal'],
  ['break', 'Break'],
  ['arrears', 'Arrears'],
]

function CriticalChartTooltip({ anchor, children }) {
  const [position, setPosition] = useState(null)

  useEffect(() => {
    if (!anchor) return undefined

    const updatePosition = () => {
      const bounds = anchor.getBoundingClientRect()
      const margin = 12
      const tooltipWidth = Math.min(280, window.innerWidth - margin * 2)
      const left = Math.max(
        margin + tooltipWidth / 2,
        Math.min(window.innerWidth - margin - tooltipWidth / 2, bounds.left + bounds.width / 2),
      )
      const placeAbove = bounds.top >= 160
      setPosition({
        anchor,
        left,
        top: placeAbove ? bounds.top - 8 : bounds.bottom + 8,
        transform: placeAbove ? 'translate(-50%, -100%)' : 'translateX(-50%)',
      })
    }

    const frame = window.requestAnimationFrame(updatePosition)
    window.addEventListener('resize', updatePosition)
    window.addEventListener('scroll', updatePosition, true)
    return () => {
      window.cancelAnimationFrame(frame)
      window.removeEventListener('resize', updatePosition)
      window.removeEventListener('scroll', updatePosition, true)
    }
  }, [anchor])

  if (!anchor || position?.anchor !== anchor) return null

  return createPortal(
    <div
      className="chart-tooltip critical-chart-tooltip"
      role="tooltip"
      style={{
        left: position.left,
        top: position.top,
        transform: position.transform,
      }}
    >
      {children}
    </div>,
    document.body,
  )
}

function KpiCard({ category, count, onOpen, loading }) {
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
          >
            {loading ? '…' : count}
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

function RevenuePropertiesChart({
  properties,
  totalExposure,
  timeframe,
  loading,
  selectedProperty,
  onPropertyChange,
  onTooltipChange,
  onTooltipDismiss,
}) {
  const timeframeText = timeframe === 'over90' ? 'over 90 days' : `next ${timeframe} days`
  const maxRent = Math.max(150000, ...properties.map((property) => property.rent || 0))
  const axisMaximum = Math.ceil(maxRent / 50000) * 50000
  const axisTicks = [0, 1, 2, 3].map((index) => (axisMaximum / 3) * index)

  return (
    <article className="critical-chart-card critical-revenue-chart-card">
      <header className="critical-chart-heading">
        <h2>High-Revenue Properties with Upcoming Critical Dates</h2>
        <p>Monthly rent roll for properties with deadlines in {timeframeText}</p>
      </header>
      <div className="property-chart-wrap" aria-busy={loading}>
        {loading ? <p className="critical-chart-empty">Loading properties…</p> : properties.length ? (
          <div
            className="property-chart-rows"
            role="group"
            aria-label="Horizontal bar chart of high-revenue properties with upcoming critical dates"
          >
            {properties.map((property, index) => {
              const rent = property.rent || 0
              const color = index % 2 === 0 ? 'teal' : 'slate'
              const isSelected = String(property.propertyId) === String(selectedProperty)
              const isDimmed = selectedProperty !== 'all' && !isSelected
              return (
                <button
                  type="button"
                  className={`property-chart-row${isSelected ? ' is-selected' : ''}${isDimmed ? ' is-dimmed' : ''}`}
                  key={property.propertyId}
                  aria-label={`${property.name}, $${(rent / 1000).toFixed(1)}K monthly rent, ${property.event}, due in ${property.days} days`}
                  aria-pressed={isSelected}
                  onClick={() => onPropertyChange(isSelected ? 'all' : String(property.propertyId))}
                  onMouseEnter={(event) => onTooltipChange({
                    type: 'property',
                    property,
                    anchor: event.currentTarget,
                  })}
                  onMouseLeave={(event) => {
                    if (document.activeElement !== event.currentTarget) {
                      onTooltipDismiss(event.currentTarget)
                    }
                  }}
                  onFocus={(event) => onTooltipChange({
                    type: 'property',
                    property,
                    anchor: event.currentTarget,
                  })}
                  onBlur={(event) => {
                    if (!event.currentTarget.matches(':hover')) {
                      onTooltipDismiss(event.currentTarget)
                    }
                  }}
                >
                  <div className="property-chart-label">
                    <strong title={property.name}>{property.name}</strong>
                    <span>{property.event} · {property.days}d</span>
                  </div>
                  <div className="property-chart-track">
                    <span
                      className={`property-chart-bar ${color}`}
                      style={{ width: `${Math.min(100, (rent / axisMaximum) * 100)}%` }}
                    />
                  </div>
                  <span className="property-chart-value">${(rent / 1000).toFixed(1)}K</span>
                </button>
              )
            })}
            <div className="property-chart-axis" aria-hidden="true">
              <span />
              <div>
                {axisTicks.map((value) => (
                  <span key={value}>{value === 0 ? '$0' : `$${Math.round(value / 1000)}K`}</span>
                ))}
              </div>
              <span />
            </div>
          </div>
        ) : (
          <p className="critical-chart-empty">No properties have upcoming critical dates in this timeframe.</p>
        )}
      </div>
      <footer className="critical-chart-footer">
        <span>All qualifying properties</span>
        <strong>${((totalExposure || 0) / 1000).toFixed(1)}K/mo</strong>
      </footer>
    </article>
  )
}

function TenantDeadlinesChart({
  tenants,
  totalEvents,
  loading,
  selectedTenant,
  onTenantChange,
  onTooltipChange,
  onTooltipDismiss,
}) {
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
      <div className="tenant-chart-rows" aria-busy={loading}>
        {loading ? <p className="critical-chart-empty">Loading tenants…</p> : tenants.length ? tenants.map((tenant, index) => {
          const tenantId = tenant.tenantId == null ? null : String(tenant.tenantId)
          const isSelected = tenantId != null && tenantId === String(selectedTenant)
          const isDimmed = selectedTenant !== 'all' && !isSelected
          return (
          <button
            type="button"
            className={`tenant-chart-row${isSelected ? ' is-selected' : ''}${isDimmed ? ' is-dimmed' : ''}`}
            key={tenant.tenantId ?? tenant.name ?? index}
            aria-label={`${tenant.name}, ${tenant.total} deadlines`}
            aria-pressed={isSelected}
            onClick={() => onTenantChange(isSelected ? 'all' : tenantId)}
            onMouseEnter={(event) => onTooltipChange({
              type: 'tenant',
              tenant,
              anchor: event.currentTarget,
            })}
            onMouseLeave={(event) => {
              if (document.activeElement !== event.currentTarget) {
                onTooltipDismiss(event.currentTarget)
              }
            }}
            onFocus={(event) => onTooltipChange({
              type: 'tenant',
              tenant,
              anchor: event.currentTarget,
            })}
            onBlur={(event) => {
              if (!event.currentTarget.matches(':hover')) {
                onTooltipDismiss(event.currentTarget)
              }
            }}
          >
            <div className="tenant-chart-label">
              <span>{tenant.name}</span>
              <strong>{tenant.total} deadlines</strong>
            </div>
            <div className="tenant-chart-bar" aria-label={`${tenant.total} upcoming deadlines`}>
              {Object.entries(tenant.counts)
                .filter(([, count]) => count > 0)
                .map(([type, count]) => (
                <span
                  className={`tenant-segment ${type}`}
                  key={type}
                  style={{ flexGrow: count }}
                />
              ))}
            </div>
          </button>
        )}) : <p className="critical-chart-empty">No tenants have upcoming critical dates in this timeframe.</p>}
      </div>
      <footer className="critical-chart-footer">
        <span>Top {tenants.length} Tenants</span>
        <strong>{totalEvents} upcoming events</strong>
      </footer>
    </article>
  )
}

function HorizonChart({
  horizons,
  totalEvents,
  immediateEvents,
  loading,
  onTooltipChange,
  onTooltipDismiss,
}) {
  const [hoveredHorizon, setHoveredHorizon] = useState(null)
  const horizonSegments = horizons.map((horizon, index) => {
    const dashLength = totalEvents ? (horizon.count / totalEvents) * DONUT_CIRCUMFERENCE : 0
    const dashOffset = horizons.slice(0, index).reduce(
      (offset, prior) => offset + (totalEvents
        ? (prior.count / totalEvents) * DONUT_CIRCUMFERENCE
        : 0),
      0,
    )
    const segment = { ...horizon, dashLength, dashOffset }
    return segment
  })
  const showTooltip = (horizon, anchor) => {
    setHoveredHorizon({ key: horizon.key, anchor })
    onTooltipChange({ type: 'horizon', horizon, anchor })
  }
  const hideTooltip = (anchor) => {
    setHoveredHorizon((current) => (current?.anchor === anchor ? null : current))
    onTooltipDismiss(anchor)
  }

  return (
    <article className="critical-chart-card">
      <header className="critical-chart-heading">
        <h2>Critical Dates by Horizon</h2>
        <p>All upcoming deadlines across horizons (ignores days filter)</p>
      </header>
      <div className="horizon-chart-content" aria-busy={loading}>
        {loading ? <p className="critical-chart-empty">Loading horizons…</p> : (
          <>
            <div className="horizon-donut">
              <svg viewBox="0 0 140 140" role="img" aria-label="Donut chart of critical dates grouped into five time horizons">
                <g transform="rotate(-90 70 70)">
                  {horizonSegments.filter((horizon) => horizon.count > 0).map((horizon) => (
                    <circle
                      key={horizon.key}
                      cx="70"
                      cy="70"
                      r="50"
                      fill="none"
                      stroke={HORIZON_COLORS[horizon.key]}
                      strokeWidth="22"
                      strokeDasharray={`${horizon.dashLength} ${DONUT_CIRCUMFERENCE}`}
                      strokeDashoffset={-horizon.dashOffset}
                      tabIndex="0"
                      role="img"
                      aria-label={`${horizon.label}: ${horizon.count} dates, ${totalEvents > 0 ? ((horizon.count / totalEvents) * 100).toFixed(1) : '0.0'}%`}
                      className={hoveredHorizon && hoveredHorizon.key !== horizon.key ? 'is-dimmed' : ''}
                      onMouseEnter={(event) => showTooltip(horizon, event.currentTarget)}
                      onMouseLeave={(event) => {
                        if (document.activeElement !== event.currentTarget) {
                          hideTooltip(event.currentTarget)
                        }
                      }}
                      onFocus={(event) => showTooltip(horizon, event.currentTarget)}
                      onBlur={(event) => {
                        if (!event.currentTarget.matches(':hover')) {
                          hideTooltip(event.currentTarget)
                        }
                      }}
                    />
                  ))}
                </g>
              </svg>
              <div className="horizon-donut-center">
                <strong>{totalEvents}</strong>
                <span>Total</span>
              </div>
            </div>
            <div className="horizon-legend">
              {horizons.map((horizon) => (
                <div
                  className={`horizon-legend-row${hoveredHorizon && hoveredHorizon.key !== horizon.key ? ' is-dimmed' : ''}`}
                  key={horizon.key}
                  tabIndex="0"
                  role="img"
                  aria-label={`${horizon.label}: ${horizon.count} dates, ${totalEvents > 0 ? ((horizon.count / totalEvents) * 100).toFixed(1) : '0.0'}%`}
                  onMouseEnter={(event) => showTooltip(horizon, event.currentTarget)}
                  onMouseLeave={(event) => {
                    if (document.activeElement !== event.currentTarget) {
                      hideTooltip(event.currentTarget)
                    }
                  }}
                  onFocus={(event) => showTooltip(horizon, event.currentTarget)}
                  onBlur={(event) => {
                    if (!event.currentTarget.matches(':hover')) {
                      hideTooltip(event.currentTarget)
                    }
                  }}
                >
                  <span><i style={{ backgroundColor: HORIZON_COLORS[horizon.key] }} />{horizon.label}</span>
                  <strong>{horizon.count}</strong>
                </div>
              ))}
            </div>
          </>
        )}
      </div>
      <footer className="critical-chart-footer">
        <span>Immediate Window (0–14d)</span>
        <strong>{immediateEvents} dates</strong>
      </footer>
    </article>
  )
}

function CriticalDatesPage() {
  const navigate = useNavigate()
  const [searchText, setSearchText] = useState('')
  const [property, setProperty] = useState('all')
  const [tenantFilter, setTenantFilter] = useState('all')
  const [timeframe, setTimeframe] = useState('14')
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [retryCount, setRetryCount] = useState(0)
  const [isModalOpen, setIsModalOpen] = useState(false)
  const [selectedCategory, setSelectedCategory] = useState(KPI_CATEGORIES[0])
  const [activeTooltip, setActiveTooltip] = useState(null)
  const closeButtonRef = useRef(null)
  const lastTriggerRef = useRef(null)
  const propertyOptions = data?.propertyOptions || []
  const tenantOptions = data?.tenantOptions || []
  const sampleItems = (data?.items || []).filter(
    (item) => item.eventKey === selectedCategory.key,
  )
  const activeCategoryCount = data?.counts?.[selectedCategory.key] ?? 0
  const activeTimeframe = TIMEFRAMES.find((option) => option.value === timeframe).label

  useEffect(() => {
    const controller = new AbortController()
    const timeout = window.setTimeout(async () => {
      setLoading(true)
      setError('')
      try {
        const response = await fetchCriticalDates({
          search: searchText,
          propertyId: property,
          tenantId: tenantFilter,
          timeframe,
          signal: controller.signal,
        })
        setData(response)
      } catch (requestError) {
        if (!controller.signal.aborted) {
          setError(requestError.message || 'Unable to load critical dates.')
        }
      } finally {
        if (!controller.signal.aborted) setLoading(false)
      }
    }, searchText ? 250 : 0)

    return () => {
      window.clearTimeout(timeout)
      controller.abort()
    }
  }, [searchText, property, tenantFilter, timeframe, retryCount])

  const closeModal = () => {
    setIsModalOpen(false)
    window.setTimeout(() => lastTriggerRef.current?.focus(), 0)
  }

  const openModal = (category, trigger) => {
    setSelectedCategory(category)
    lastTriggerRef.current = trigger
    setIsModalOpen(true)
  }

  const openLeaseDetails = (leaseId) => {
    setIsModalOpen(false)
    navigate(`/contracts?leaseId=${encodeURIComponent(String(leaseId))}`)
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

  const dismissTooltip = (anchor) => {
    setActiveTooltip((current) => (current?.anchor === anchor ? null : current))
  }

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
              {propertyOptions.map((option) => (
                <option key={option.id} value={option.id}>{option.label}</option>
              ))}
            </select>
            <select aria-label="Tenant" value={tenantFilter} onChange={(event) => setTenantFilter(event.target.value)}>
              <option value="all">All Tenants</option>
              {tenantOptions.map((tenant) => (
                <option key={tenant.id} value={tenant.id}>{tenant.label}</option>
              ))}
            </select>
            <select
              className="critical-timeframe-select"
              aria-label="Timeframe"
              value={timeframe}
              onChange={(event) => setTimeframe(event.target.value)}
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
              count={error ? '—' : data?.counts?.[category.key] ?? 0}
              onOpen={openModal}
              loading={loading}
              key={category.key}
            />
          ))}
        </section>

        {error ? (
          <section className="critical-data-error" role="alert">
            <p>{error}</p>
            <button type="button" onClick={() => setRetryCount((count) => count + 1)}>Retry</button>
          </section>
        ) : (
          <section className="critical-chart-grid" aria-label="Critical date analytics" aria-busy={loading}>
            <RevenuePropertiesChart
              properties={data?.highRevenueProperties || []}
              totalExposure={data?.totalExposure || 0}
              timeframe={timeframe}
              loading={loading}
              selectedProperty={property}
              onPropertyChange={setProperty}
              onTooltipChange={setActiveTooltip}
              onTooltipDismiss={dismissTooltip}
            />
            <TenantDeadlinesChart
              tenants={data?.topTenants || []}
              totalEvents={data?.totalTenantEvents || 0}
              loading={loading}
              selectedTenant={tenantFilter}
              onTenantChange={setTenantFilter}
              onTooltipChange={setActiveTooltip}
              onTooltipDismiss={dismissTooltip}
            />
            <HorizonChart
              horizons={data?.horizons || []}
              totalEvents={data?.totalEvents || 0}
              immediateEvents={data?.immediateEvents || 0}
              loading={loading}
              onTooltipChange={setActiveTooltip}
              onTooltipDismiss={dismissTooltip}
            />
          </section>
        )}
        {!error && activeTooltip?.type === 'property' && (
          <CriticalChartTooltip anchor={activeTooltip.anchor}>
            <strong>{activeTooltip.property.name}</strong>
            <span>${((activeTooltip.property.rent || 0) / 1000).toFixed(1)}K/mo monthly rent roll</span>
            <span>Nearest event: {activeTooltip.property.event}</span>
            <span>{activeTooltip.property.days} days until deadline</span>
            <span>{String(activeTooltip.property.propertyId) === String(property) ? 'Click to clear filter' : 'Click to filter'}</span>
          </CriticalChartTooltip>
        )}
        {!error && activeTooltip?.type === 'tenant' && (
          <CriticalChartTooltip anchor={activeTooltip.anchor}>
            <strong>{activeTooltip.tenant.name}</strong>
            <span>{activeTooltip.tenant.total} total deadlines</span>
            {TENANT_EVENT_TYPES
              .filter(([type]) => (activeTooltip.tenant.counts?.[type] || 0) > 0)
              .map(([type, label]) => (
                <span key={type}>{label}: {activeTooltip.tenant.counts[type]}</span>
              ))}
            {activeTooltip.tenant.tenantId != null && (
              <span>{String(activeTooltip.tenant.tenantId) === String(tenantFilter) ? 'Click to clear filter' : 'Click to filter'}</span>
            )}
          </CriticalChartTooltip>
        )}
        {!error && activeTooltip?.type === 'horizon' && (
          <CriticalChartTooltip anchor={activeTooltip.anchor}>
            <strong>{activeTooltip.horizon.label}</strong>
            <span>{activeTooltip.horizon.count.toLocaleString('en-US')} dates</span>
            <span>{data?.totalEvents > 0
              ? `${((activeTooltip.horizon.count / data.totalEvents) * 100).toFixed(1)}% of total`
              : '0.0% of total'}
            </span>
          </CriticalChartTooltip>
        )}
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
                  <strong>{error ? '—' : loading ? '…' : activeCategoryCount}</strong>
                </div>
                <div className="critical-modal-metric">
                  <span>Active timeframe</span>
                  <strong>{activeTimeframe}</strong>
                </div>
              </div>
              <section
                className="critical-modal-upcoming"
                aria-labelledby="critical-modal-upcoming-title"
                aria-busy={loading}
              >
                <h3 id="critical-modal-upcoming-title">Sample upcoming items</h3>
                {error ? (
                  <p className="critical-modal-empty" role="alert">{error}</p>
                ) : loading ? (
                  <p className="critical-modal-empty">Loading matching items…</p>
                ) : sampleItems.length > 0 ? (
                  <ul>
                    {sampleItems.map((item, index) => (
                      <li key={`${item.eventKey || selectedCategory.key}-${item.leaseId ?? 'lease'}-${item.id ?? index}-${index}`}>
                        <button
                          type="button"
                          className="critical-modal-item-button"
                          onClick={() => openLeaseDetails(item.leaseId)}
                          disabled={item.leaseId == null}
                        >
                          <span className="critical-modal-item-details">
                            <strong>{item.propertyName || 'Property unavailable'} · {item.tenantName || 'Tenant unavailable'}</strong>
                            <span>{item.event} · Due in {item.days} days</span>
                          </span>
                          <strong>${((item.rent || 0) / 1000).toFixed(1)}K/mo</strong>
                        </button>
                      </li>
                    ))}
                  </ul>
                ) : (
                  <p className="critical-modal-empty">No upcoming items match these filters.</p>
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
