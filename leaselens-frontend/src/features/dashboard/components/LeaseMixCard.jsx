import { Cell, Pie, PieChart, ResponsiveContainer, Tooltip } from 'recharts'

const leaseTypes = [
  { name: 'Long-Term', detail: '(2+ years)', countKey: 'longTermCount', percentageKey: 'longTermPercentage', color: '#0D9488' },
  { name: 'Medium-Term', detail: '(1–2 years)', countKey: 'mediumTermCount', percentageKey: 'mediumTermPercentage', color: '#94A3B8' },
  { name: 'Short-Term', detail: '(< 1 year)', countKey: 'shortTermCount', percentageKey: 'shortTermPercentage', color: '#334155' },
]

function DonutTooltip({ active, payload }) {
  if (!active || !payload?.length) return null
  const item = payload[0].payload
  return (
    <div className="chart-tooltip">
      <strong>{item.name}</strong>
      <span>{item.count.toLocaleString('en-US')} leases · {item.percentage.toFixed(2)}%</span>
    </div>
  )
}

function LeaseMixCard({ leaseDurationMix, loading }) {
  const data = leaseTypes.map((leaseType) => {
    const count = leaseDurationMix?.[leaseType.countKey]
    const percentage = leaseDurationMix?.[leaseType.percentageKey]
    return {
      ...leaseType,
      count: Number.isFinite(count) ? count : 0,
      percentage: Number.isFinite(percentage) ? percentage : 0,
      value: Number.isFinite(percentage) ? percentage : 0,
    }
  })
  const totalActiveLeases = leaseDurationMix?.totalActiveLeases
  const hasLeaseData = Number.isFinite(totalActiveLeases) && totalActiveLeases > 0

  return (
    <article className="chart-card lease-card">
      <h2>Lease Duration Mix</h2>
      <div className="lease-mix-content">
        <div className="donut-wrap">
          {hasLeaseData ? (
            <ResponsiveContainer width="100%" height="100%">
              <PieChart>
                <Pie data={data} dataKey="value" nameKey="name" cx="50%" cy="50%" innerRadius="62%" outerRadius="88%" startAngle={90} endAngle={-270} stroke="#FFFFFF" strokeWidth={1} paddingAngle={0} animationDuration={850}>
                  {data.map((item) => <Cell key={item.name} fill={item.color} />)}
                </Pie>
                <Tooltip
                  content={<DonutTooltip />}
                  offset={14}
                  wrapperStyle={{ zIndex: 20, pointerEvents: 'none' }}
                  allowEscapeViewBox={{ x: true, y: true }}
                />
              </PieChart>
            </ResponsiveContainer>
          ) : (
            <div className="chart-empty-state">{loading ? 'Loading chart data…' : 'No active leases yet.'}</div>
          )}
          <div className="donut-center">
            <strong className="tabular">{Number.isFinite(totalActiveLeases) ? totalActiveLeases.toLocaleString('en-US') : '—'}</strong>
            <span>Leases</span>
          </div>
        </div>
        <div className="lease-legend" aria-label="Lease duration legend">
          {data.map((item) => (
            <div className="lease-legend-item" key={item.name}>
              <i style={{ background: item.color }} />
              <span><strong>{item.name}</strong><small>{item.detail} ({item.count.toLocaleString('en-US')} · {item.percentage.toFixed(2)}%)</small></span>
            </div>
          ))}
        </div>
      </div>
    </article>
  )
}

export default LeaseMixCard
