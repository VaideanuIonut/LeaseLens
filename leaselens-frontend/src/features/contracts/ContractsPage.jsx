import { useEffect, useMemo, useRef, useState } from 'react'
import {
  Building2,
  CalendarDays,
  ChevronLeft,
  ChevronRight,
  FileUp,
  Search,
  X,
} from 'lucide-react'
import { useSearchParams } from 'react-router-dom'
import AppShell from '../dashboard/components/AppShell'
import {
  fetchContractPageIndex,
  fetchContractDetail,
  fetchContractsPage,
  fetchProperties,
} from './services/contractsService'
import './ContractsPage.css'

const STATUS_FILTERS = [
  { label: 'All', value: 'ALL' },
  { label: 'Active', value: 'ACTIVE' },
  { label: 'Expiring Soon', value: 'EXPIRING_SOON' },
  { label: 'Expired', value: 'EXPIRED' },
]

const TERM_FILTERS = [
  { label: 'All Terms', value: 'ALL' },
  { label: 'Long Term', value: 'LONG_TERM' },
  { label: 'Medium Term', value: 'MEDIUM_TERM' },
  { label: 'Short Term', value: 'SHORT_TERM' },
]

const PAGE_SIZES = [10, 20, 50]
const dateFormatter = new Intl.DateTimeFormat('en-US', {
  month: 'short',
  day: '2-digit',
  year: 'numeric',
})
const currencyFormatter = new Intl.NumberFormat('en-US', {
  style: 'currency',
  currency: 'USD',
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
})
const numberFormatter = new Intl.NumberFormat('en-US')

function formatDate(value) {
  if (!value) return '—'
  const date = new Date(`${value}T00:00:00`)
  return Number.isNaN(date.getTime()) ? '—' : dateFormatter.format(date)
}

function formatMoney(value) {
  return typeof value === 'number' && Number.isFinite(value)
    ? currencyFormatter.format(value)
    : '—'
}

function formatArea(value) {
  return typeof value === 'number' && Number.isFinite(value)
    ? `${numberFormatter.format(value)} sq ft`
    : 'Area unavailable'
}

function formatDuration(days) {
  if (!Number.isFinite(days) || days < 0) return '—'
  const years = Math.floor(days / 365)
  const months = Math.floor((days % 365) / 30.4375)
  if (years && months) return `${years} yr${years === 1 ? '' : 's'} · ${months} mo${months === 1 ? '' : 's'}`
  if (years) return `${years} yr${years === 1 ? '' : 's'}`
  if (months) return `${months} mo${months === 1 ? '' : 's'}`
  return `${days} day${days === 1 ? '' : 's'}`
}

function formatRemaining(contract) {
  if (contract.status === 'EXPIRED' || contract.remainingDays == null) return 'Ended'
  return `${formatDuration(contract.durationDays)} · ${formatDuration(contract.remainingDays)} left`
}

function getMonogram(name) {
  return (name || 'Tenant')
    .trim()
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part.charAt(0).toUpperCase())
    .join('')
}

function readableStatus(value) {
  if (!value) return 'Unknown'
  return value.replaceAll('_', ' ').toLowerCase().replace(/\b\w/g, (letter) => letter.toUpperCase())
}

function statusClass(value) {
  return (value || 'unknown').toLowerCase().replaceAll('_', '-')
}

function paymentLabel(value) {
  if (value === 'CURRENT') return 'Current'
  if (value === 'PARTIAL') return 'Partial'
  if (value === 'OVERDUE') return 'Overdue'
  return readableStatus(value)
}

function getPageNumbers(currentPage, totalPages) {
  if (totalPages <= 7) return Array.from({ length: totalPages }, (_, index) => index)
  const candidates = new Set([0, 1, currentPage - 1, currentPage, currentPage + 1, totalPages - 1])
  const pages = [...candidates].filter((page) => page >= 0 && page < totalPages).sort((a, b) => a - b)
  const result = []
  pages.forEach((page, index) => {
    if (index && page - pages[index - 1] > 1) result.push('ellipsis')
    result.push(page)
  })
  return result
}

function ContractStatus({ value }) {
  const label = value === 'EXPIRING_SOON' ? 'Expiring Soon' : readableStatus(value)
  return <span className={`contract-status contract-status-${statusClass(value)}`}>{label}</span>
}

function LoadingRows() {
  return Array.from({ length: 5 }, (_, index) => (
    <tr className="contract-skeleton-row" key={index} aria-hidden="true">
      {Array.from({ length: 6 }, (_, cellIndex) => (
        <td key={cellIndex}><span className="contract-skeleton" /></td>
      ))}
    </tr>
  ))
}

function ContractDetails({ contract, loading, error, onRetry, onClose, isOffCurrentPage }) {
  if (loading) {
    return (
      <aside className="contract-details-card" aria-label="Contract details loading">
        <div className="details-loading-heading"><span className="contract-skeleton" /><span className="contract-skeleton" /></div>
        <div className="details-loading-metrics">
          {[0, 1, 2].map((item) => <span className="contract-skeleton" key={item} />)}
        </div>
        <div className="details-loading-content"><span className="contract-skeleton" /><span className="contract-skeleton" /><span className="contract-skeleton" /></div>
      </aside>
    )
  }

  if (error || !contract) {
    return (
      <aside className="contract-details-card" aria-label="Contract details">
        <div className="contract-details-header">
          <h2>Contract Details</h2>
          <button type="button" className="details-close-button" onClick={onClose} aria-label="Close contract details"><X size={16} /></button>
        </div>
        <div className="details-error" role="alert">
          <p>{error || 'Contract details are unavailable.'}</p>
          <button type="button" onClick={onRetry}>Retry</button>
        </div>
      </aside>
    )
  }

  return (
    <aside className="contract-details-card" aria-label="Contract details">
      <div className="contract-details-header">
        <div>
          <h2>Contract Details</h2>
          <p className="details-contract-reference">{contract.contractCode} · {contract.tenantName || 'Tenant'}</p>
        </div>
        <button type="button" className="details-close-button" onClick={onClose} aria-label="Close contract details"><X size={16} /></button>
      </div>
      <div className="details-identity">
        <span className={`contract-status contract-status-${statusClass(contract.status)}`}>
          {contract.status === 'ACTIVE' ? 'Active' : readableStatus(contract.status)}
        </span>
        {isOffCurrentPage && <span className="details-page-note">Not on current page</span>}
      </div>

      <section className="details-metrics" aria-label="Contract rent metrics">
        <article className="details-metric">
          <span>Initial Rent</span>
          <strong>{formatMoney(contract.initialRentAmount)}</strong>
        </article>
        <article className="details-metric details-metric-highlight">
          <span>Effective Rent</span>
          <strong>{formatMoney(contract.effectiveMonthlyRent)}</strong>
        </article>
        <article className="details-metric">
          <span>Deposit</span>
          <strong>{formatMoney(contract.securityDeposit)}</strong>
        </article>
      </section>

      <section className="details-section">
        <h3>Leased Units</h3>
        {contract.unitDetails?.length ? (
          <ul className="details-units">
            {contract.unitDetails.map((unit) => (
              <li key={unit.id}>
                <span className="detail-unit-number"><Building2 size={11} /> {unit.number} · Floor {unit.floor ?? '—'}</span>
                <span>{formatArea(unit.area)}</span>
              </li>
            ))}
          </ul>
        ) : <p className="details-empty">No leased units listed.</p>}
      </section>

      <section className="details-section">
        <h3>Critical Dates</h3>
        {contract.criticalDates?.length ? (
          <ul className="critical-date-list">
            {contract.criticalDates.map((milestone, index) => (
              <li key={`${milestone.type}-${milestone.date}-${index}`}>
                <div>
                  <strong>{milestone.type}</strong>
                  <span>{formatDate(milestone.date)}</span>
                </div>
                <span className={`milestone-status milestone-status-${statusClass(milestone.status)}`}>
                  {readableStatus(milestone.status)}
                </span>
              </li>
            ))}
          </ul>
        ) : <p className="details-empty">No critical dates recorded.</p>}
      </section>

      <section className="details-section details-rent-section">
        <h3>Recent Rent Roll (Last 6 Months)</h3>
        {contract.recentRentRoll?.length ? (
          <div className="rent-roll-scroll">
            <table className="rent-roll-table">
              <thead>
                <tr><th>Due Date</th><th>Due</th><th>Paid</th><th>Status</th></tr>
              </thead>
              <tbody>
                {contract.recentRentRoll.map((row, index) => (
                  <tr key={`${row.dueDate}-${index}`}>
                    <td>{formatDate(row.dueDate)}</td>
                    <td>{formatMoney(row.amountDue)}</td>
                    <td>{formatMoney(row.amountPaid)}</td>
                    <td><span className={`rent-status rent-status-${statusClass(row.status)}`}>{readableStatus(row.status)}</span></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : <p className="details-empty">No recent rent roll entries.</p>}
      </section>
    </aside>
  )
}

function ContractsPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const selectedLeaseId = searchParams.get('leaseId')
  const [searchText, setSearchText] = useState('')
  const [debouncedSearch, setDebouncedSearch] = useState('')
  const [status, setStatus] = useState('ALL')
  const [propertyId, setPropertyId] = useState('')
  const [termLength, setTermLength] = useState('ALL')
  const [page, setPage] = useState(0)
  const [size, setSize] = useState(10)
  const [pageData, setPageData] = useState(null)
  const [selectedContractIdState, setSelectedContractIdState] = useState(null)
  const [properties, setProperties] = useState([])
  const [propertiesError, setPropertiesError] = useState('')
  const [actionMessage, setActionMessage] = useState('')
  const [listError, setListError] = useState('')
  const [pageLookupError, setPageLookupError] = useState('')
  const [detail, setDetail] = useState(null)
  const [detailError, setDetailError] = useState('')
  const [resolvedDetailId, setResolvedDetailId] = useState(null)
  const [resolvedRequestKey, setResolvedRequestKey] = useState('')
  const [listRetryToken, setListRetryToken] = useState(0)
  const [detailRetryToken, setDetailRetryToken] = useState(0)
  const didAutoSelect = useRef(false)
  const handledLeaseIdRef = useRef(null)
  const selectedContractId = selectedContractIdState

  useEffect(() => {
    const timer = window.setTimeout(() => setDebouncedSearch(searchText.trim()), 300)
    return () => window.clearTimeout(timer)
  }, [searchText])

  useEffect(() => {
    if (!selectedLeaseId) {
      handledLeaseIdRef.current = null
      return
    }
    if (handledLeaseIdRef.current === selectedLeaseId) return

    handledLeaseIdRef.current = selectedLeaseId
    const matchingContract = pageData?.content?.find(
      (contract) => String(contract.id) === String(selectedLeaseId),
    )
    setDetailError('')
    setResolvedDetailId(null)
    setPageLookupError('')
    setSelectedContractIdState(matchingContract?.id ?? selectedLeaseId)
  }, [selectedLeaseId, pageData])

  useEffect(() => {
    if (!selectedLeaseId) return undefined

    const controller = new AbortController()
    fetchContractPageIndex({
      leaseId: selectedLeaseId,
      search: debouncedSearch,
      status,
      propertyId,
      termLength,
      size,
      signal: controller.signal,
    })
      .then((targetPage) => {
        if (controller.signal.aborted) return
        setPageLookupError('')
        setPage(targetPage)
      })
      .catch((error) => {
        if (controller.signal.aborted) return
        setPageLookupError(error.message || 'Unable to locate this contract in the list.')
      })

    return () => controller.abort()
  }, [selectedLeaseId, debouncedSearch, status, propertyId, termLength, size])

  const requestKey = useMemo(
    () => JSON.stringify([debouncedSearch, status, propertyId, termLength, page, size, listRetryToken]),
    [debouncedSearch, status, propertyId, termLength, page, size, listRetryToken],
  )
  const loading = resolvedRequestKey !== requestKey

  useEffect(() => {
    const controller = new AbortController()
    fetchContractsPage({
      search: debouncedSearch,
      status,
      propertyId,
      termLength,
      page,
      size,
      signal: controller.signal,
    })
      .then((data) => {
        if (controller.signal.aborted) return
        setPageData(data)
        setListError('')
        setSelectedContractIdState((currentId) => {
          if (handledLeaseIdRef.current != null) return currentId
          if (currentId != null && data.content.some((contract) => String(contract.id) === String(currentId))) return currentId
          if (!didAutoSelect.current) {
            didAutoSelect.current = true
            return data.content[0]?.id ?? null
          }
          return null
        })
      })
      .catch((error) => {
        if (controller.signal.aborted) return
        setListError(error.message || 'We could not load contracts.')
      })
      .finally(() => {
        if (!controller.signal.aborted) setResolvedRequestKey(requestKey)
      })
    return () => controller.abort()
  }, [debouncedSearch, status, propertyId, termLength, page, size, requestKey])

  useEffect(() => {
    const controller = new AbortController()
    fetchProperties({ signal: controller.signal })
      .then((data) => {
        if (!controller.signal.aborted) setProperties(data)
      })
      .catch((error) => {
        if (!controller.signal.aborted) setPropertiesError(error.message || 'We could not load properties.')
      })
    return () => controller.abort()
  }, [])

  useEffect(() => {
    if (selectedContractId == null) return undefined
    const controller = new AbortController()
    fetchContractDetail(selectedContractId, { signal: controller.signal })
      .then((data) => {
        if (controller.signal.aborted) return
        setDetail(data)
        setDetailError('')
      })
      .catch((error) => {
        if (!controller.signal.aborted) setDetailError(error.message || 'We could not load this contract.')
      })
      .finally(() => {
        if (!controller.signal.aborted) setResolvedDetailId(selectedContractId)
      })
    return () => controller.abort()
  }, [selectedContractId, detailRetryToken])

  useEffect(() => {
    if (
      selectedLeaseId == null
      || loading
      || !pageData
      || selectedContractId == null
      || String(selectedContractId) !== String(selectedLeaseId)
    ) return

    const row = Array.from(document.querySelectorAll('.contracts-table [data-contract-id]'))
      .find((element) => element.dataset.contractId === String(selectedContractId))
    row?.scrollIntoView?.({ block: 'center', behavior: 'smooth' })
  }, [selectedLeaseId, selectedContractId, pageData, loading])

  const retryContracts = () => {
    setListError('')
    setListRetryToken((token) => token + 1)
  }

  const totalElements = pageData?.totalElements ?? 0
  const totalPages = pageData?.totalPages ?? 0
  const pageNumbers = getPageNumbers(page, totalPages)
  const visibleStart = totalElements ? page * size + 1 : 0
  const visibleEnd = Math.min((page + 1) * size, totalElements)
  const selectedListItem = selectedContractId == null
    ? null
    : pageData?.content?.find((contract) => String(contract.id) === String(selectedContractId))
  const isOffCurrentPage = selectedContractId != null
    && !loading
    && pageData != null
    && !pageData.content?.some((contract) => String(contract.id) === String(selectedContractId))
  const detailLoading = selectedContractId != null && (
    resolvedDetailId == null || String(resolvedDetailId) !== String(selectedContractId)
  )

  const resetFilters = () => {
    setSearchText('')
    setDebouncedSearch('')
    setStatus('ALL')
    setPropertyId('')
    setTermLength('ALL')
    setPage(0)
    setSize(10)
  }

  const updateStatus = (value) => {
    setStatus(value)
    setPage(0)
  }

  const updateProperty = (value) => {
    setPropertyId(value)
    setPage(0)
  }

  const updateTermLength = (value) => {
    setTermLength(value)
    setPage(0)
  }

  const updatePageSize = (value) => {
    setSize(Number(value))
    setPage(0)
  }

  const clearLeaseIdFromUrl = () => {
    if (selectedLeaseId == null) return
    setPageLookupError('')
    setSearchParams((currentParams) => {
      const nextParams = new URLSearchParams(currentParams)
      nextParams.delete('leaseId')
      return nextParams
    }, { replace: true })
  }

  const selectContract = (contract) => {
    if (selectedContractId != null && String(selectedContractId) === String(contract.id)) {
      setSelectedContractIdState(null)
      clearLeaseIdFromUrl()
      return
    }
    setResolvedDetailId(null)
    setDetailError('')
    setSelectedContractIdState(contract.id)
    clearLeaseIdFromUrl()
  }

  const showPlaceholder = (feature) => {
    setActionMessage(`${feature} is not available yet.`)
    window.setTimeout(() => setActionMessage(''), 3500)
  }

  return (
    <AppShell>
      <main className="contracts-main">
        <header className="contracts-page-header">
          <div className="contracts-heading">
            <h1>Contracts</h1>
            <p>Manage active and historical lease agreements across your portfolio</p>
          </div>
          <div className="contracts-page-actions">
            {pageData?.summary && (
              <div className="contracts-summary" aria-label="Contract summary">
                <span><strong>{numberFormatter.format(pageData.summary.total)}</strong> Total</span>
                <i aria-hidden="true" />
                <span><strong className="summary-active">{numberFormatter.format(pageData.summary.active)}</strong> Active</span>
                <i aria-hidden="true" />
                <span><strong>{numberFormatter.format(pageData.summary.expired)}</strong> Expired</span>
              </div>
            )}
            <button type="button" className="contract-action-button contract-upload-button" onClick={() => showPlaceholder('PDF upload')}>
              <FileUp size={14} /> Upload Lease PDF
            </button>
            <button type="button" className="contract-action-button contract-add-button" onClick={() => showPlaceholder('Contract creation')}>
              + Add Contract
            </button>
            {actionMessage && <span className="contract-action-message" role="status">{actionMessage}</span>}
          </div>
        </header>

        <section className="contracts-filter-bar" aria-label="Filter contracts">
          <label className="contracts-search">
            <Search size={15} aria-hidden="true" />
            <input
              type="search"
              placeholder="Search tenant, company, property, or unit..."
              value={searchText}
              onChange={(event) => {
                setSearchText(event.target.value)
                setPage(0)
              }}
              aria-label="Search contracts"
            />
          </label>
          <div className="contracts-status-filters" role="group" aria-label="Filter by status">
            {STATUS_FILTERS.map((filter) => (
              <button
                type="button"
                key={filter.value}
                className={status === filter.value ? 'status-filter active' : 'status-filter'}
                aria-pressed={status === filter.value}
                onClick={() => updateStatus(filter.value)}
              >
                {filter.label}
              </button>
            ))}
          </div>
          <label className="contracts-select-label">
            <span className="visually-hidden">Property</span>
            <select value={propertyId} onChange={(event) => updateProperty(event.target.value)}>
              <option value="">All Properties</option>
              {properties.map((property) => (
                <option key={property.id} value={property.id}>{property.name}</option>
              ))}
            </select>
          </label>
          <label className="contracts-select-label contracts-term-select">
            <span className="visually-hidden">Term length</span>
            <select value={termLength} onChange={(event) => updateTermLength(event.target.value)}>
              {TERM_FILTERS.map((filter) => <option key={filter.value} value={filter.value}>{filter.label}</option>)}
            </select>
          </label>
          <button type="button" className="contracts-reset-button" onClick={resetFilters}>Reset</button>
        </section>
        {propertiesError && <p className="contracts-property-warning" role="status">{propertiesError}</p>}
        {selectedLeaseId && pageLookupError && <p className="contracts-property-warning" role="status">{pageLookupError}</p>}

        {listError && resolvedRequestKey === requestKey && (
          <div className="contracts-error" role="alert">
            <span>{listError}</span>
            <button type="button" onClick={retryContracts}>Retry</button>
          </div>
        )}

        <section className={`contracts-workspace${selectedContractId != null ? ' has-selection' : ''}`} aria-label="Contracts and contract details">
          <div className="contracts-table-card">
            <div className="contracts-table-scroll">
              <table className="contracts-table">
                <thead>
                  <tr>
                    <th scope="col">Tenant</th>
                    <th scope="col">Property &amp; Units</th>
                    <th scope="col">Lease Term</th>
                    <th scope="col">Monthly Rent</th>
                    <th scope="col">Payment</th>
                    <th scope="col">Status</th>
                  </tr>
                </thead>
                <tbody>
                  {loading ? <LoadingRows /> : pageData?.content?.map((contract) => (
                    <tr
                      key={contract.id}
                      data-contract-id={String(contract.id)}
                      className={selectedContractId != null && String(selectedContractId) === String(contract.id) ? 'contract-row selected' : 'contract-row'}
                      aria-selected={selectedContractId != null && String(selectedContractId) === String(contract.id)}
                      tabIndex={0}
                      onClick={() => selectContract(contract)}
                      onKeyDown={(event) => {
                        if (event.key === 'Enter' || event.key === ' ') {
                          event.preventDefault()
                          selectContract(contract)
                        }
                      }}
                    >
                      <td>
                        <div className="tenant-cell">
                          <span className="tenant-monogram">{getMonogram(contract.tenantName)}</span>
                          <span className="tenant-copy">
                            <strong>{contract.tenantName || 'Tenant'}</strong>
                            <span>{contract.contactName || 'Contact unavailable'}</span>
                            {contract.contactEmail?.trim() ? (
                              <a
                                href={`mailto:${contract.contactEmail.trim()}`}
                                onClick={(event) => event.stopPropagation()}
                              >
                                {contract.contactEmail.trim()}
                              </a>
                            ) : <span>Email unavailable</span>}
                          </span>
                        </div>
                      </td>
                      <td>
                        <div className="property-cell">
                          <strong>{contract.propertyName || 'Property unavailable'}</strong>
                          <div className="unit-badges">
                            {(contract.units || []).length ? contract.units.map((unit) => (
                              <span className="unit-badge" key={unit}>{unit}</span>
                            )) : <span className="unit-badge">No units</span>}
                          </div>
                          <span className="property-area">{formatArea(contract.totalAreaSqFt)}</span>
                        </div>
                      </td>
                      <td>
                        <div className="lease-term-cell">
                          <span>{formatDate(contract.startDate)} – {formatDate(contract.endDate)}</span>
                          <small>{formatRemaining(contract)}</small>
                        </div>
                      </td>
                      <td>
                        <div className="monthly-rent-cell">
                          <strong>{formatMoney(contract.effectiveMonthlyRent)}</strong>
                          {contract.indexed && <span className="indexed-badge">Indexed</span>}
                        </div>
                      </td>
                      <td>
                        <span className={`payment-health payment-health-${statusClass(contract.paymentHealth)}`}>
                          <i aria-hidden="true" />{paymentLabel(contract.paymentHealth)}
                        </span>
                      </td>
                      <td><ContractStatus value={contract.status} /></td>
                    </tr>
                  ))}
                  {!loading && !listError && !pageData?.content?.length && (
                    <tr>
                      <td className="contracts-empty-cell" colSpan="6">
                        <div className="contracts-empty-state">
                          <CalendarDays size={23} />
                          <strong>No contracts match these filters</strong>
                          <span>Try adjusting your search or resetting the filters.</span>
                          <button type="button" onClick={resetFilters}>Reset filters</button>
                        </div>
                      </td>
                    </tr>
                  )}
                  {!loading && listError && !pageData?.content?.length && (
                    <tr><td className="contracts-empty-cell" colSpan="6">Contracts could not be loaded.</td></tr>
                  )}
                </tbody>
              </table>
            </div>
            <footer className="contracts-pagination">
              <span className="pagination-range">Showing {visibleStart}–{visibleEnd} of {numberFormatter.format(totalElements)}</span>
              <label className="page-size-control">
                <span>Show</span>
                <select value={size} onChange={(event) => updatePageSize(event.target.value)} aria-label="Contracts per page">
                  {PAGE_SIZES.map((pageSize) => <option key={pageSize} value={pageSize}>{pageSize}</option>)}
                </select>
              </label>
              <nav className="pagination-controls" aria-label="Contracts pages">
                <button type="button" className="pagination-arrow" onClick={() => setPage((currentPage) => Math.max(0, currentPage - 1))} disabled={page === 0 || loading}>
                  <ChevronLeft size={14} /><span>Previous</span>
                </button>
                {pageNumbers.map((pageNumber, index) => pageNumber === 'ellipsis' ? (
                  <span className="pagination-ellipsis" key={`ellipsis-${index}`}>…</span>
                ) : (
                  <button
                    type="button"
                    key={pageNumber}
                    className={page === pageNumber ? 'pagination-page active' : 'pagination-page'}
                    aria-label={`Page ${pageNumber + 1}`}
                    aria-current={page === pageNumber ? 'page' : undefined}
                    onClick={() => setPage(pageNumber)}
                    disabled={loading}
                  >
                    {pageNumber + 1}
                  </button>
                ))}
                <button type="button" className="pagination-arrow" onClick={() => setPage((currentPage) => Math.min(totalPages - 1, currentPage + 1))} disabled={page >= totalPages - 1 || loading || totalPages === 0}>
                  <span>Next</span><ChevronRight size={14} />
                </button>
              </nav>
            </footer>
          </div>

          {selectedContractId != null && (
            <ContractDetails
              contract={detail?.id != null && selectedContractId != null && String(detail.id) === String(selectedContractId) ? detail : null}
              loading={detailLoading}
              error={selectedContractId != null && resolvedDetailId != null && String(resolvedDetailId) === String(selectedContractId) ? detailError : ''}
              isOffCurrentPage={isOffCurrentPage}
              onRetry={() => {
                setResolvedDetailId(null)
                setDetailError('')
                setDetailRetryToken((token) => token + 1)
              }}
              onClose={() => {
                setSelectedContractIdState(null)
                clearLeaseIdFromUrl()
              }}
            />
          )}
        </section>
        {selectedListItem && <span className="visually-hidden" aria-live="polite">Selected {selectedListItem.tenantName || 'contract'}</span>}
      </main>
    </AppShell>
  )
}

export default ContractsPage
