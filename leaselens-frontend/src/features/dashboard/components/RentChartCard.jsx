import { Area, AreaChart, CartesianGrid, Line, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'

const currencyFormatter = new Intl.NumberFormat('en-US', {
  style: 'currency',
  currency: 'USD',
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
})

function formatMonth(month) {
  const [year, monthNumber] = month.split('-').map(Number)
  if (!year || monthNumber < 1 || monthNumber > 12) return null
  const date = new Date(Date.UTC(year, monthNumber - 1))
  return {
    month: new Intl.DateTimeFormat('en-US', { month: 'short', timeZone: 'UTC' }).format(date),
    dateLabel: new Intl.DateTimeFormat('en-US', { month: 'short', year: 'numeric', timeZone: 'UTC' }).format(date),
  }
}

function formatRentAxis(value) {
  if (value >= 1_000_000) return `$${(value / 1_000_000).toLocaleString('en-US', { maximumFractionDigits: 1 })}M`
  if (value >= 1_000) return `$${(value / 1_000).toLocaleString('en-US', { maximumFractionDigits: 0 })}K`
  return `$${Math.round(value)}`
}

function getNiceDomain(maximum) {
  const roughStep = maximum > 0 ? maximum / 5 : 200
  const magnitude = 10 ** Math.floor(Math.log10(roughStep))
  const normalizedStep = roughStep / magnitude
  const niceStep = normalizedStep <= 1 ? 1 : normalizedStep <= 2 ? 2 : normalizedStep <= 5 ? 5 : 10
  const step = niceStep * magnitude
  const upperBound = step * 5
  return {
    upperBound,
    ticks: Array.from({ length: 6 }, (_, index) => step * index),
  }
}

function ChartTooltip({ active, payload, label }) {
  if (!active || !payload?.length) return null
  return (
    <div className="chart-tooltip">
      <span>{label}</span>
      {payload.map((item) => (
        <strong key={item.dataKey} style={{ color: item.dataKey === 'contracted' ? '#334155' : '#0D9488' }}>
          {item.name}: {currencyFormatter.format(item.value)}
        </strong>
      ))}
    </div>
  )
}

function RentChartCard({ monthlyRentTrend = [], loading }) {
  const data = (Array.isArray(monthlyRentTrend) ? monthlyRentTrend : [])
    .map((item) => {
      const month = typeof item?.month === 'string' ? formatMonth(item.month) : null
      if (!month) return null
      return {
        ...month,
        contracted: Number.isFinite(item.contractedRent) ? item.contractedRent : 0,
        collected: Number.isFinite(item.collectedRent) ? item.collectedRent : 0,
      }
    })
    .filter(Boolean)
  const maximum = data.reduce((max, item) => Math.max(max, item.contracted, item.collected), 0)
  const domain = getNiceDomain(maximum)

  return (
    <article className="chart-card rent-chart-card">
      <h2>Contracted vs. Collected Rent (Last 12 Months)</h2>
      <div className="rent-chart-wrap">
        {data.length > 0 ? (
          <ResponsiveContainer width="100%" height="100%">
            <AreaChart data={data} margin={{ top: 12, right: 14, bottom: 0, left: 0 }}>
              <defs>
                <linearGradient id="collectedFill" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stopColor="#0D9488" stopOpacity="0.82" />
                  <stop offset="100%" stopColor="#0D9488" stopOpacity="0.18" />
                </linearGradient>
              </defs>
              <CartesianGrid stroke="#E2E8F0" strokeDasharray="3 3" vertical />
              <XAxis dataKey="month" tick={{ fill: '#334155', fontSize: 9 }} axisLine={{ stroke: '#94A3B8' }} tickLine={false} interval="preserveStartEnd" />
              <YAxis domain={[0, domain.upperBound]} ticks={domain.ticks} tickFormatter={formatRentAxis} tick={{ fill: '#334155', fontSize: 10 }} axisLine={{ stroke: '#94A3B8' }} tickLine={false} width={50} />
              <Tooltip content={<ChartTooltip />} cursor={{ stroke: '#94A3B8', strokeDasharray: '3 3' }} />
              <Area type="monotone" dataKey="collected" name="Collected Rent" fill="url(#collectedFill)" stroke="#0D9488" strokeWidth={1.5} animationDuration={900} />
              <Line type="monotone" dataKey="contracted" name="Contracted Rent" stroke="#334155" strokeWidth={2} dot={false} activeDot={{ r: 4, fill: '#334155', stroke: '#fff', strokeWidth: 2 }} animationDuration={900} />
            </AreaChart>
          </ResponsiveContainer>
        ) : (
          <div className="chart-empty-state">{loading ? 'Loading chart data…' : 'No rent trend data available.'}</div>
        )}
      </div>
      <div className="chart-legend rent-legend">
        <span><i className="legend-dot contracted" />Contracted Rent (Base Rent + Escalations)</span>
        <span><i className="legend-dot collected" />Collected Rent</span>
      </div>
    </article>
  )
}

export default RentChartCard
