import { getJson } from '../../../services/apiClient'

export async function fetchOverviewDashboard({ signal } = {}) {
  return getJson('/api/dashboard/overview', { signal })
}
