import { useCallback, useEffect, useRef, useState } from 'react'
import AppShell from './components/AppShell'
import KpiCard from './components/KpiCard'
import RentChartCard from './components/RentChartCard'
import LeaseMixCard from './components/LeaseMixCard'
import RevenueChartCard from './components/RevenueChartCard'
import { fetchOverviewDashboard } from './services/dashboardService'
import './OverviewPage.css'

function OverviewPage() {
  const [dashboard, setDashboard] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const requestController = useRef(null)

  const requestDashboard = useCallback((signal) => fetchOverviewDashboard({ signal }), [])

  useEffect(() => {
    const controller = new AbortController()
    requestController.current = controller
    requestDashboard(controller.signal)
      .then((data) => {
        if (!controller.signal.aborted) setDashboard(data)
      })
      .catch((requestError) => {
        if (!controller.signal.aborted) {
          setError(requestError.message || 'We could not load your portfolio overview.')
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false)
      })
    return () => {
      controller.abort()
      requestController.current?.abort()
      requestController.current = null
    }
  }, [requestDashboard])

  const retryLoad = () => {
    requestController.current?.abort()
    const controller = new AbortController()
    requestController.current = controller
    setLoading(true)
    setError('')
    requestDashboard(controller.signal)
      .then((data) => {
        if (!controller.signal.aborted) setDashboard(data)
      })
      .catch((requestError) => {
        if (!controller.signal.aborted) {
          setError(requestError.message || 'We could not load your portfolio overview.')
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false)
      })
  }

  return (
    <AppShell>
      <main className="overview-main">
        <section className="hero-banner" aria-label="Portfolio overview">
          <div className="hero-overlay" aria-hidden="true" />
          <div className="hero-content">
            <div>
              <h1>A Clearer View of What You Own.</h1>
              <p>One always-current view of the assets, tenants, and value across your portfolio.</p>
            </div>
            <div className="hero-actions">
              <button type="button" className="hero-button hero-button-light">Upload Lease PDF</button>
              <button type="button" className="hero-button hero-button-primary">+ Add Contract</button>
            </div>
          </div>
        </section>

        {loading && <p className="overview-status" role="status">Loading your portfolio overview…</p>}
        {error && (
          <div className="overview-error" role="alert">
            <span>{error}</span>
            <button type="button" onClick={retryLoad} disabled={loading}>Retry</button>
          </div>
        )}

        <section className="kpi-grid" aria-label="Portfolio key metrics">
          <KpiCard variant="properties" data={dashboard} loading={loading} />
          <KpiCard variant="tenants" data={dashboard} loading={loading} />
          <KpiCard variant="rent" data={dashboard} loading={loading} />
          <KpiCard variant="occupancy" data={dashboard} loading={loading} />
        </section>

        <section className="chart-grid" aria-label="Portfolio charts">
          <RentChartCard monthlyRentTrend={dashboard?.monthlyRentTrend} loading={loading} />
          <LeaseMixCard leaseDurationMix={dashboard?.leaseDurationMix} loading={loading} />
          <RevenueChartCard topRevenueProperties={dashboard?.topRevenueProperties} loading={loading} />
        </section>
      </main>
    </AppShell>
  )
}

export default OverviewPage
