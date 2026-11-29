import { Bar, BarChart, CartesianGrid, LabelList, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'

function formatThousands(value) {
  if (value === 0) return '$0'
  return `$${value.toFixed(1)}K`
}

function getDomain(maximum) {
  const roughStep = maximum > 0 ? maximum / 4 : 0.25
  const magnitude = 10 ** Math.floor(Math.log10(roughStep))
  const normalizedStep = roughStep / magnitude
  const niceStep = normalizedStep <= 1 ? 1 : normalizedStep <= 2 ? 2 : normalizedStep <= 5 ? 5 : 10
  const step = niceStep * magnitude
  return {
    maximum: step * 4,
    ticks: Array.from({ length: 5 }, (_, index) => step * index),
  }
}

function RevenueTooltip({ active, payload, label }) {
  if (!active || !payload?.length) return null
  return (
    <div className="chart-tooltip">
      <strong>{label}</strong>
      <span>{formatThousands(payload[0].value)} monthly rent</span>
    </div>
  )
}

function RevenueChartCard({ topRevenueProperties = [], loading }) {
  const data = (Array.isArray(topRevenueProperties) ? topRevenueProperties : [])
    .filter((property) => Number.isFinite(property?.monthlyRent))
    .map((property) => ({
      name: property.propertyName || 'Unnamed property',
      value: property.monthlyRent / 1000,
    }))
  const maxValue = data.reduce((max, property) => Math.max(max, property.value), 0)
  const domain = getDomain(maxValue)

  return (
    <article className="chart-card revenue-card">
      <h2>Top Revenue-Generating Properties</h2>
      <div className="revenue-chart-wrap">
        {data.length > 0 ? (
          <ResponsiveContainer width="100%" height="100%">
            <BarChart data={data} layout="vertical" margin={{ top: 18, right: 36, bottom: 8, left: -18 }} barCategoryGap="26%">
              <CartesianGrid stroke="#E2E8F0" strokeDasharray="3 3" horizontal={false} />
              <XAxis type="number" domain={[0, domain.maximum]} ticks={domain.ticks} tickFormatter={formatThousands} tick={{ fill: '#334155', fontSize: 9.5 }} axisLine={{ stroke: '#94A3B8' }} tickLine={false} />
              <YAxis type="category" dataKey="name" width={116} tick={{ fill: '#334155', fontSize: 9.5, textAnchor: 'end' }} axisLine={false} tickLine={false} />
              <Tooltip content={<RevenueTooltip />} cursor={{ fill: '#F8FAFC' }} />
              <Bar dataKey="value" radius={[0, 3, 3, 0]} isAnimationActive animationDuration={900} shape={(props) => {
                const { x, y, width, height, index } = props
                return <rect x={x} y={y} width={width} height={height} rx={3} fill={index % 2 === 0 ? '#0D9488' : '#334155'} />
              }}>
                <LabelList dataKey="value" position="right" formatter={formatThousands} style={{ fill: '#334155', fontSize: 9.5, fontWeight: 500 }} />
              </Bar>
            </BarChart>
          </ResponsiveContainer>
        ) : (
          <div className="chart-empty-state">{loading ? 'Loading chart data…' : 'No revenue property data available.'}</div>
        )}
      </div>
      <div className="axis-caption">Monthly Rent Total Portfolio</div>
    </article>
  )
}

export default RevenueChartCard
