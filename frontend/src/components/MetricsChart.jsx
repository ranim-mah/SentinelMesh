import {
  Area,
  AreaChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis
} from 'recharts'

export default function MetricsChart({ data, variant = 'overview' }) {
  if (variant === 'large') {
    return (
      <div className="large-chart">
        <ResponsiveContainer width="100%" height="100%">
          <AreaChart data={data}>
            <CartesianGrid stroke="#202b3c" strokeDasharray="3 5"/>
            <XAxis dataKey="time" tick={{fill:'#78869b',fontSize:11}}/>
            <YAxis domain={[0,100]} unit="%"/>
            <Tooltip contentStyle={{background:'#111c2c',border:'1px solid #29384c',borderRadius:10}}/>
            <Area dataKey="cpu" name="CPU" stroke="#36a9ff" fill="#36a9ff" fillOpacity={.12}/>
            <Area dataKey="ram" name="RAM" stroke="#9b8cff" fill="#9b8cff" fillOpacity={.12}/>
            <Area dataKey="disk" name="Disk" stroke="#38cda0" fill="#38cda0" fillOpacity={.08}/>
          </AreaChart>
        </ResponsiveContainer>
      </div>
    )
  }

  return (
    <div className="chart">
      <ResponsiveContainer width="100%" height="100%">
        <AreaChart data={data}>
          <defs>
            <linearGradient id="cpuFill" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stopColor="#36a9ff" stopOpacity={0.25}/>
              <stop offset="100%" stopColor="#36a9ff" stopOpacity={0}/>
            </linearGradient>
            <linearGradient id="ramFill" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stopColor="#9b8cff" stopOpacity={0.2}/>
              <stop offset="100%" stopColor="#9b8cff" stopOpacity={0}/>
            </linearGradient>
          </defs>
          <CartesianGrid stroke="#202b3c" strokeDasharray="3 5" vertical={false}/>
          <XAxis dataKey="time" tick={{fill:'#78869b',fontSize:10}} axisLine={false} tickLine={false}/>
          <YAxis domain={[0,100]} tick={{fill:'#78869b',fontSize:10}} axisLine={false} tickLine={false} unit="%" width={40}/>
          <Tooltip contentStyle={{background:'#111c2c',border:'1px solid #29384c',borderRadius:10,color:'#fff'}}/>
          <Area type="monotone" dataKey="cpu" name="CPU" stroke="#36a9ff" fill="url(#cpuFill)" strokeWidth={2} dot={false}/>
          <Area type="monotone" dataKey="ram" name="Memory" stroke="#9b8cff" fill="url(#ramFill)" strokeWidth={2} dot={false}/>
          <Area type="monotone" dataKey="disk" name="Disk" stroke="#38cda0" fill="none" strokeWidth={2} dot={false}/>
        </AreaChart>
      </ResponsiveContainer>
    </div>
  )
}
