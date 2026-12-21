import { getJson } from '../../../services/apiClient'

export function fetchCriticalDates({
  search,
  propertyId = 'all',
  tenantId = 'all',
  timeframe = '14',
  signal,
} = {}) {
  const params = new URLSearchParams({ propertyId, tenantId, timeframe })
  if (search?.trim()) params.set('search', search.trim())

  return getJson(`/api/critical-dates?${params.toString()}`, { signal })
}
