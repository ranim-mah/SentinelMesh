import { lazy, Suspense, useCallback, useEffect, useMemo, useState } from 'react'
import {
  Activity, AlertTriangle, Bell, CheckCircle2, ChevronDown,
  CircleHelp, Clock3, Cpu, Database, Gauge, HardDrive,
  LayoutDashboard, Menu, Network, RefreshCw, Search,
  Server, Settings, Shield, ShieldCheck, Terminal,
  Wifi, X, Zap, MemoryStick, ArrowUpRight, CircleDot
} from 'lucide-react'
import './App.css'

const MetricsChart = lazy(() => import('./components/MetricsChart.jsx'))

const NAV = [
  { id: 'overview', label: 'Overview', icon: LayoutDashboard, group: 'MONITORING' },
  { id: 'nodes', label: 'Nodes', icon: Server },
  { id: 'monitoring', label: 'Live Monitoring', icon: Activity },
  { id: 'topology', label: 'Network Topology', icon: Network },
  { id: 'alerts', label: 'Alert Center', icon: Bell, group: 'OPERATIONS' },
  { id: 'healing', label: 'Self-Healing', icon: ShieldCheck },
  { id: 'logs', label: 'Logs Explorer', icon: Terminal },
  { id: 'infrastructure', label: 'Infrastructure', icon: Database, group: 'SYSTEM' },
]

const API = {
  status: '/api/nodes/status',
  nodes: '/api/nodes',
  latest: '/api/metrics/latest',
  metrics: '/api/metrics',
  alerts: '/api/alerts',
  recoveries: '/api/recoveries',
  logs: '/api/logs?limit=150',
  infrastructure: '/api/infrastructure',
  health: '/actuator/health'
}

const number = (v) => Number(v ?? 0)
const pct = (v) => `${number(v).toFixed(1)}%`
const date = (v) => v ? new Date(v).toLocaleString() : '—'
const shortTime = (v) => v ? new Date(v).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' }) : '—'
const statusColor = (s) => String(s || '').toUpperCase() === 'UP' ? 'green' : 'red'

function App() {
  const [page, setPage] = useState('overview')
  const [data, setData] = useState({
    status: [], nodes: [], latest: [], metrics: [], alerts: [], recoveries: [],
    logs: { lines: [], count: 0, file: '' },
    infrastructure: { components: [], checked_at: null }
  })
  const [backend, setBackend] = useState('checking')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [lastUpdate, setLastUpdate] = useState(null)
  const [mobileMenu, setMobileMenu] = useState(false)
  const [search, setSearch] = useState('')
  const [range, setRange] = useState('60')

  const refresh = useCallback(async (initial = false) => {
    if (initial) setLoading(true)
    try {
      const entries = Object.entries(API)
      const results = await Promise.allSettled(entries.map(async ([key, url]) => {
        const response = await fetch(url, { cache: 'no-store' })
        if (!response.ok) throw new Error(`${key}: HTTP ${response.status}`)
        return [key, await response.json()]
      }))

      const next = {}
      const failures = []
      results.forEach((result, index) => {
        const key = entries[index][0]
        if (result.status === 'fulfilled') next[result.value[0]] = result.value[1]
        else failures.push(`${key} (${result.reason?.message || 'request failed'})`)
      })

      setData(previous => ({ ...previous, ...next }))
      const coreFailures = failures.filter(
        item => !item.startsWith('logs ') && !item.startsWith('infrastructure ')
      )
      setBackend(next.health?.status === 'UP' && coreFailures.length === 0
        ? 'online'
        : next.health?.status === 'UP' ? 'degraded' : 'offline')
      setError(failures.length
        ? `Certaines données ne sont pas disponibles : ${failures.join(' · ')}`
        : '')
      if (Object.keys(next).length) setLastUpdate(new Date())
    } catch (e) {
      setBackend('offline')
      setError(e.message || 'Unable to contact the backend')
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    refresh(true)
    const timer = setInterval(() => refresh(false), 5000)
    return () => clearInterval(timer)
  }, [refresh])

  const nodes = data.status
  const online = nodes.filter(n => n.status === 'UP').length
  const activeAlerts = data.alerts.filter(a =>
    Number(a.resolved) === 0 && !String(a.alert_type || '').includes('RECOVERED')
  )
  const successful = data.recoveries.filter(r => r.status === 'EXECUTED').length
  const failed = data.recoveries.filter(r => r.status === 'FAILED').length

  const chartData = useMemo(() => {
    return [...data.metrics]
      .sort((a, b) => new Date(a.metric_timestamp) - new Date(b.metric_timestamp))
      .slice(-Number(range))
      .map(m => ({
        time: shortTime(m.metric_timestamp),
        node: m.node_id,
        cpu: number(m.cpu_usage),
        ram: number(m.ram_usage),
        disk: number(m.disk_usage)
      }))
  }, [data.metrics, range])

  const filteredAlerts = data.alerts.filter(a =>
    `${a.node_id} ${a.alert_type} ${a.message} ${a.severity}`
      .toLowerCase().includes(search.toLowerCase())
  )

  const filteredRecoveries = data.recoveries.filter(r =>
    `${r.node_id} ${r.action} ${r.status} ${r.details}`
      .toLowerCase().includes(search.toLowerCase())
  )

  const currentPage = NAV.find(n => n.id === page)

  return (
    <div className="app-shell">
      {mobileMenu && <button className="mobile-overlay" onClick={() => setMobileMenu(false)} aria-label="Close menu" />}
      <aside className={`sidebar ${mobileMenu ? 'sidebar-open' : ''}`}>
        <div className="brand">
          <div className="brand-mark"><Shield size={23} /></div>
          <div><div className="brand-name">SENTINEL<span>MESH</span></div><div className="brand-sub">INFRASTRUCTURE COMMAND</div></div>
          <button className="mobile-close" onClick={() => setMobileMenu(false)}><X size={19}/></button>
        </div>
        <div className="workspace"><div className="workspace-dot"/><div><strong>Production environment</strong><small>Distributed infrastructure</small></div><ChevronDown size={15}/></div>
        <nav className="nav">
          {NAV.map((item, index) => (
            <div key={item.id}>
              {item.group && <div className="nav-group">{item.group}</div>}
              <button className={`nav-item ${page === item.id ? 'active' : ''}`} onClick={() => { setPage(item.id); setMobileMenu(false) }}>
                <item.icon size={18}/><span>{item.label}</span>
                {item.id === 'alerts' && activeAlerts.length > 0 && <span className="nav-count">{activeAlerts.length}</span>}
              </button>
            </div>
          ))}
        </nav>
        <div className="sidebar-bottom">
          <div className="sidebar-status"><span className={`status-dot ${backend === 'online' ? 'pulse' : 'offline'}`}/><div><strong>{backend === 'online' ? 'Backend connected' : backend === 'checking' ? 'Connecting...' : 'Backend unavailable'}</strong><small>Spring Boot · :8080</small></div></div>
          <button className="nav-item" onClick={() => setPage('settings')}><Settings size={18}/><span>Settings</span></button>
          <div className="version">SENTINELMESH · v1.0.0</div>
        </div>
      </aside>

      <main className="main">
        <header className="topbar">
          <div className="top-left">
            <button className="mobile-toggle" onClick={() => setMobileMenu(true)}><Menu/></button>
            <div className="breadcrumb">Workspace <span>/</span> <strong>{currentPage?.label || 'Settings'}</strong></div>
          </div>
          <div className="top-actions">
            <div className={`connection ${backend}`}><span className="status-dot"/>{backend === 'online' ? 'System operational' : backend === 'checking' ? 'Connecting' : 'Connection issue'}</div>
            <button className="icon-button" title="Refresh data" onClick={() => refresh(false)}><RefreshCw size={17}/></button>
            <div className="avatar">SM</div>
          </div>
        </header>

        <div className="content">
          {error && <div className="error-banner"><AlertTriangle size={18}/><div><strong>Backend connection problem</strong><span>{error}. Check that Spring Boot is running on port 8080.</span></div><button onClick={() => refresh(false)}>Retry</button></div>}

          <div className="page-heading">
            <div><div className="eyebrow">SENTINELMESH / CONTROL CENTER</div><h1>{currentPage?.label || 'Settings'}</h1><p>{pageDescription(page)}</p></div>
            <div className="heading-actions"><span className="updated"><span className="live-dot"/> Live data · {lastUpdate ? shortTime(lastUpdate) : 'Waiting'}</span><button className="btn-secondary" onClick={() => refresh(false)}><RefreshCw size={15}/> Refresh</button></div>
          </div>

          {page === 'overview' && <Overview nodes={nodes} online={online} alerts={activeAlerts} recoveries={data.recoveries} successful={successful} failed={failed} chartData={chartData} range={range} setRange={setRange} loading={loading} metricsCount={data.metrics.length} onNavigate={setPage}/>}
          {page === 'nodes' && <Nodes nodes={nodes} loading={loading}/>}
          {page === 'monitoring' && <Monitoring nodes={nodes} chartData={chartData} range={range} setRange={setRange}/>}
          {page === 'topology' && <Topology nodes={nodes}/>}
          {page === 'alerts' && <Alerts alerts={filteredAlerts} search={search} setSearch={setSearch}/>}
          {page === 'healing' && <Healing recoveries={filteredRecoveries} search={search} setSearch={setSearch} successful={successful} failed={failed}/>}
          {page === 'logs' && <Logs logs={data.logs} onRefresh={() => refresh(false)}/>}
          {page === 'infrastructure' && <Infrastructure infrastructure={data.infrastructure} backend={backend} nodes={nodes}/>}
          {page === 'settings' && <SettingsPage/>}
          <footer className="footer"><span>© 2026 SentinelMesh · Distributed Infrastructure Monitoring</span><span>Auto-refresh every 5 seconds</span></footer>
        </div>
      </main>
    </div>
  )
}

function pageDescription(page) {
  return ({
    overview: 'Real-time visibility across your distributed infrastructure.',
    nodes: 'Monitor the health and resource utilization of every connected node.',
    monitoring: 'Explore CPU, memory and disk metrics collected from your agents.',
    topology: 'Visual representation of the SentinelMesh monitoring architecture.',
    alerts: 'Review detected incidents, severity and resolution status.',
    healing: 'Track automated recovery operations and execution outcomes.',
    logs: 'Centralized logging visibility for your infrastructure.',
    infrastructure: 'Services and components powering the SentinelMesh platform.',
    settings: 'Application information and current connection configuration.'
  })[page] || 'SentinelMesh control center'
}

function StatCard({ label, value, note, icon: Icon, color, onClick }) {
  return <button className="stat-card" onClick={onClick}><div className="stat-top"><span>{label}</span><span className={`stat-icon ${color}`}><Icon size={19}/></span></div><div className="stat-value">{value}</div><div className="stat-note">{note}</div></button>
}

function Panel({ title, subtitle, action, children, className = '' }) {
  return <section className={`panel ${className}`}><div className="panel-head"><div><h3>{title}</h3>{subtitle && <p>{subtitle}</p>}</div>{action}</div>{children}</section>
}

function Overview({ nodes, online, alerts, recoveries, successful, failed, chartData, range, setRange, loading, metricsCount, onNavigate }) {
  const latestRecoveries = recoveries.slice(0, 5)
  return <>
    <div className="hero-strip"><div className="hero-symbol"><ShieldCheck size={28}/></div><div className="hero-copy"><strong>Infrastructure overview</strong><span>{online} of {nodes.length} monitored nodes are operational.</span></div><div className="hero-right"><span className="live-dot"/> REAL-TIME MONITORING</div></div>
    <div className="stats-grid">
      <StatCard label="Total Nodes" value={nodes.length} note="Registered monitoring agents" icon={Server} color="blue" onClick={() => onNavigate('nodes')}/>
      <StatCard label="Online Nodes" value={`${online}/${nodes.length}`} note={`${nodes.length - online} node(s) need attention`} icon={Wifi} color="green" onClick={() => onNavigate('nodes')}/>
      <StatCard label="Active Incidents" value={alerts.length} note="Unresolved alert records" icon={AlertTriangle} color="orange" onClick={() => onNavigate('alerts')}/>
      <StatCard label="Successful Recoveries" value={successful} note={`${failed} failed · ${recoveries.length} total attempts`} icon={ShieldCheck} color="purple" onClick={() => onNavigate('healing')}/>
    </div>
    <div className="dashboard-grid">
      <Panel title="Resource utilization" subtitle="Recent samples from all monitored nodes" className="chart-panel" action={<select value={range} onChange={e => setRange(e.target.value)} className="select-small"><option value="30">Last 30</option><option value="60">Last 60</option><option value="120">Last 120</option><option value="300">Last 300</option></select>}>
        <div className="chart-legend"><span><i className="legend-cpu"/> CPU</span><span><i className="legend-ram"/> Memory</span><span><i className="legend-disk"/> Disk</span></div>
        {chartData.length ? <Suspense fallback={<div className="chart" aria-label="Loading chart"/>}><MetricsChart data={chartData} variant="overview"/></Suspense> : <Empty text={loading ? 'Loading metric history...' : 'No metric history available'}/>}
        <div className="chart-foot">{metricsCount.toLocaleString()} metric records available · Values are percentages</div>
      </Panel>
      <Panel title="Node health" subtitle="Current agent status" action={<button className="text-action" onClick={() => onNavigate('nodes')}>View all <ArrowUpRight size={14}/></button>}>
        <div className="node-list">{nodes.map(n => <NodeRow key={n.node_id} node={n}/>)}</div>
        {!nodes.length && <Empty text="No nodes reported yet"/>}
      </Panel>
    </div>
    <div className="dashboard-grid lower-grid">
      <Panel title="Recent alerts" subtitle="Latest detected events" action={<button className="text-action" onClick={() => onNavigate('alerts')}>All alerts <ArrowUpRight size={14}/></button>}>
        <div className="table-wrap"><table><thead><tr><th>EVENT</th><th>NODE</th><th>SEVERITY</th><th>TIME</th></tr></thead><tbody>{alerts.slice(0,5).map(a => <tr key={a.id}><td><strong>{a.alert_type}</strong><small>{a.message}</small></td><td>{a.node_id}</td><td><Severity value={a.severity}/></td><td>{shortTime(a.created_at)}</td></tr>)}</tbody></table>{!alerts.length && <Empty text="No active incidents"/>}</div>
      </Panel>
      <Panel title="Recovery activity" subtitle="Latest self-healing operations" action={<button className="text-action" onClick={() => onNavigate('healing')}>History <ArrowUpRight size={14}/></button>}>
        <div className="activity-list">{latestRecoveries.map(r => <div className="activity-row" key={r.id}><span className={`activity-icon ${r.status === 'EXECUTED' ? 'success' : r.status === 'FAILED' ? 'failure' : ''}`}>{r.status === 'EXECUTED' ? <CheckCircle2 size={16}/> : <AlertTriangle size={16}/>}</span><div><strong>{r.action}</strong><small>{r.node_id} · {shortTime(r.created_at)}</small></div><span className={`result ${r.status?.toLowerCase()}`}>{r.status}</span></div>)}</div>
        {!latestRecoveries.length && <Empty text="No recovery operations recorded"/>}
      </Panel>
    </div>
  </>
}

function NodeRow({ node }) {
  return <div className="node-row"><span className={`node-avatar ${statusColor(node.status)}`}><Server size={18}/></span><div className="node-info"><strong>{node.node_id}</strong><small>Last seen {node.seconds_since_last_metric ?? '—'}s ago</small></div><span className={`pill ${statusColor(node.status)}`}>{node.status}</span><div className="node-mini"><span>CPU <b>{pct(node.cpu_usage)}</b></span><span>RAM <b>{pct(node.ram_usage)}</b></span></div></div>
}

function Nodes({ nodes, loading }) {
  return <><div className="stats-grid compact"><StatCard label="Total nodes" value={nodes.length} note="Registered nodes" icon={Server} color="blue"/><StatCard label="Online" value={nodes.filter(n=>n.status==='UP').length} note="Currently reachable" icon={Wifi} color="green"/><StatCard label="Offline" value={nodes.filter(n=>n.status!=='UP').length} note="Require attention" icon={AlertTriangle} color="orange"/></div><Panel title="Connected nodes" subtitle="Live status received from NodeHealthService"><div className="node-cards">{nodes.map(n=><NodeCard key={n.node_id} node={n}/>)}</div>{!nodes.length&&<Empty text={loading?'Loading nodes...':'No nodes found'}/>}</Panel></>
}

function NodeCard({ node }) {
  return <div className="node-card"><div className="node-card-head"><span className={`node-avatar ${statusColor(node.status)}`}><Server/></span><span className={`pill ${statusColor(node.status)}`}>{node.status}</span></div><h3>{node.node_id}</h3><p>Last metric: {date(node.last_seen)}</p><div className="resource-bars"><Resource label="CPU" value={node.cpu_usage} icon={Cpu}/><Resource label="Memory" value={node.ram_usage} icon={MemoryStick}/><Resource label="Disk" value={node.disk_usage} icon={HardDrive}/></div><div className="node-card-foot"><span><Clock3 size={14}/> {node.seconds_since_last_metric ?? '—'} sec since last metric</span></div></div>
}

function resourceHealth(value) {
  const v = Math.max(0, number(value))
  if (v >= 85) return { state: 'critical', label: 'CRITICAL' }
  if (v >= 70) return { state: 'warning', label: 'WARNING' }
  return { state: 'normal', label: 'NORMAL' }
}

function Resource({ label, value, icon: Icon }) {
  const v = Math.min(100, Math.max(0, number(value)))
  const health = resourceHealth(v)

  return (
    <div className={`resource ${health.state}`}>
      <div className="resource-heading">
        <span><Icon size={14}/> {label}</span>
        <div className="resource-reading">
          <b>{pct(value)}</b>
          <small className={`resource-health ${health.state}`}>{health.label}</small>
        </div>
      </div>
      <div
        className="progress"
        role="progressbar"
        aria-label={`${label} utilization`}
        aria-valuenow={v}
        aria-valuemin={0}
        aria-valuemax={100}
      >
        <i className={health.state} style={{ width: `${v}%` }}/>
      </div>
    </div>
  )
}

function Monitoring({ nodes, chartData, range, setRange }) {
  return <><div className="stats-grid compact">{[['CPU average',avg(nodes,'cpu_usage'),'CPU'],['Memory average',avg(nodes,'ram_usage'),'RAM'],['Disk average',avg(nodes,'disk_usage'),'Disk']].map(([label,value,key])=><StatCard key={key} label={label} value={pct(value)} note={`Across ${nodes.length} current nodes`} icon={key==='CPU'?Cpu:key==='RAM'?MemoryStick:HardDrive} color="blue"/>)}</div><Panel title="Metric history" subtitle="Historical samples collected by SentinelMesh" action={<select className="select-small" value={range} onChange={e=>setRange(e.target.value)}><option value="30">Last 30</option><option value="60">Last 60</option><option value="120">Last 120</option><option value="300">Last 300</option></select>}>{chartData.length?<Suspense fallback={<div className="large-chart" aria-label="Loading chart"/>}><MetricsChart data={chartData} variant="large"/></Suspense>:<Empty text="No historical metrics available"/>}</Panel><div className="dashboard-grid">{nodes.map(n=><Panel key={n.node_id} title={n.node_id} subtitle={`Node status: ${n.status}`}><Resource label="CPU" value={n.cpu_usage} icon={Cpu}/><Resource label="Memory" value={n.ram_usage} icon={MemoryStick}/><Resource label="Disk" value={n.disk_usage} icon={HardDrive}/></Panel>)}</div></>
}
function avg(nodes,key) { return nodes.length ? nodes.reduce((s,n)=>s+number(n[key]),0)/nodes.length : 0 }

function Topology({ nodes }) {
  const central = nodes.find(n => n.node_id === 'sentinel-central')
  const children = nodes.filter(n => n.node_id !== 'sentinel-central')
  return <Panel title="Infrastructure topology" subtitle="Logical view of the current monitoring architecture"><div className="topology"><div className="topo-node central"><div className="topo-icon"><ShieldCheck size={27}/></div><strong>sentinel-central</strong><small>Central monitoring server</small><span className={`pill ${central ? statusColor(central.status) : 'warning'}`}>{central?.status || 'UNKNOWN'}</span></div><div className="topo-lines"><span/><span/></div><div className="topo-children">{children.map(n=><div className="topo-node" key={n.node_id}><div className="topo-icon"><Server size={23}/></div><strong>{n.node_id}</strong><small>Linux monitoring agent</small><span className={`pill ${statusColor(n.status)}`}>{n.status}</span></div>)}{!children.length&&<Empty text="No remote nodes reported"/>}</div></div><div className="topology-note"><Network size={17}/><span>Logical representation based on registered node identities. Network links are illustrative, not a live packet-level map.</span></div></Panel>
}

function Severity({ value }) { const v=String(value||'INFO').toLowerCase();return <span className={`severity ${v}`}>{value||'INFO'}</span> }

function SearchBox({ value, setValue }) { return <div className="search-box"><Search size={16}/><input value={value} onChange={e=>setValue(e.target.value)} placeholder="Search records..."/></div> }

function Alerts({ alerts, search, setSearch }) {
  return <Panel title="Alert records" subtitle={`${alerts.length} matching records`} action={<SearchBox value={search} setValue={setSearch}/>}><div className="table-wrap"><table><thead><tr><th>ID</th><th>TYPE</th><th>NODE</th><th>SEVERITY</th><th>MESSAGE</th><th>CREATED</th><th>STATUS</th></tr></thead><tbody>{alerts.map(a=><tr key={a.id}><td>#{a.id}</td><td><strong>{a.alert_type}</strong></td><td>{a.node_id}</td><td><Severity value={a.severity}/></td><td className="message-cell">{a.message}</td><td>{date(a.created_at)}</td><td><span className={`result ${Number(a.resolved)===1?'executed':'pending'}`}>{Number(a.resolved)===1?'RESOLVED':'OPEN'}</span></td></tr>)}</tbody></table>{!alerts.length&&<Empty text="No matching alert records"/>}</div></Panel>
}

function Healing({ recoveries, search, setSearch, successful, failed }) {
  return <><div className="stats-grid compact"><StatCard label="Executed successfully" value={successful} note="Successful operations" icon={CheckCircle2} color="green"/><StatCard label="Failed operations" value={failed} note="Review execution details" icon={AlertTriangle} color="orange"/><StatCard label="Total attempts" value={recoveries.length} note="Includes skipped cooldown attempts" icon={Zap} color="purple"/></div><Panel title="Recovery history" subtitle="Automated remediation execution records" action={<SearchBox value={search} setValue={setSearch}/>}><div className="table-wrap"><table><thead><tr><th>ID</th><th>NODE</th><th>ACTION</th><th>STATUS</th><th>DATE</th><th>EXECUTION DETAILS</th></tr></thead><tbody>{recoveries.map(r=><tr key={r.id}><td>#{r.id}</td><td>{r.node_id}</td><td><strong>{r.action}</strong></td><td><span className={`result ${r.status?.toLowerCase()}`}>{r.status}</span></td><td>{date(r.created_at)}</td><td><details className="details"><summary>View output</summary><pre>{r.details || 'No details provided'}</pre></details></td></tr>)}</tbody></table>{!recoveries.length&&<Empty text="No matching recovery records"/>}</div></Panel></>
}

function logLevel(line) {
  const match = String(line).match(/\b(TRACE|DEBUG|INFO|WARN|WARNING|ERROR|FATAL)\b/i)
  if (!match) return 'OTHER'
  const level = match[1].toUpperCase()
  return level === 'WARNING' ? 'WARN' : level
}

function logNode(line) {
  const match = String(line).match(/\b(?:sentinel-[\w.-]+|windows-node-[\w.-]+)\b/i)
  return match ? match[0] : 'Unknown source'
}

function Logs({ logs, onRefresh }) {
  const lines = Array.isArray(logs?.lines) ? logs.lines : []
  const [query, setQuery] = useState('')
  const [level, setLevel] = useState('ALL')
  const [node, setNode] = useState('ALL')

  const nodes = [...new Set(lines.map(logNode))].sort()

  const counts = lines.reduce((result, line) => {
    const current = logLevel(line)
    result[current] = (result[current] || 0) + 1
    return result
  }, {})

  const filtered = [...lines]
    .filter(line => {
      const matchesQuery = String(line).toLowerCase().includes(query.toLowerCase())
      const matchesLevel = level === 'ALL' || logLevel(line) === level
      const matchesNode = node === 'ALL' || logNode(line) === node
      return matchesQuery && matchesLevel && matchesNode
    })
    .reverse()

  return <Panel
    title="Centralized logs"
    subtitle={logs?.file || '/var/log/sentinelmesh/centralized.log'}
    action={
      <div className="logs-actions">
        <span className="log-count">{filtered.length} / {logs?.count ?? lines.length} lines</span>
        <button className="log-refresh" onClick={onRefresh} type="button">
          <RefreshCw size={13}/> Refresh
        </button>
      </div>
    }
  >
    <div className="log-stat-grid">
      <div className="log-stat">
        <span>INFO</span>
        <strong>{counts.INFO || 0}</strong>
      </div>
      <div className="log-stat warning">
        <span>WARN</span>
        <strong>{counts.WARN || 0}</strong>
      </div>
      <div className="log-stat danger">
        <span>ERROR / FATAL</span>
        <strong>{(counts.ERROR || 0) + (counts.FATAL || 0)}</strong>
      </div>
      <div className="log-stat neutral">
        <span>OTHER / UNTAGGED</span>
        <strong>{counts.OTHER || 0}</strong>
      </div>
    </div>

    <div className="logs-toolbar">
      <div className="logs-search">
        <Search size={15}/>
        <input
          type="text"
          placeholder="Search logs..."
          value={query}
          onChange={event => setQuery(event.target.value)}
        />
        {query && (
          <button type="button" title="Clear search" onClick={() => setQuery('')}>
            <X size={14}/>
          </button>
        )}
      </div>

      <select value={level} onChange={event => setLevel(event.target.value)} aria-label="Filter by log level">
        <option value="ALL">All levels</option>
        <option value="INFO">INFO</option>
        <option value="WARN">WARN</option>
        <option value="ERROR">ERROR</option>
        <option value="FATAL">FATAL</option>
        <option value="DEBUG">DEBUG</option>
        <option value="TRACE">TRACE</option>
        <option value="OTHER">OTHER</option>
      </select>

      <select value={node} onChange={event => setNode(event.target.value)} aria-label="Filter by node">
        <option value="ALL">All nodes</option>
        {nodes.map(item => <option key={item} value={item}>{item}</option>)}
      </select>
    </div>

    {filtered.length > 0 ? (
      <div className="log-viewer">
        {filtered.map((line, index) => {
          const currentLevel = logLevel(line)
          return (
            <div className="log-line log-entry" key={`${index}-${line}`}>
              <span className="log-index">{String(index + 1).padStart(3, '0')}</span>
              <span className={`log-level ${currentLevel.toLowerCase()}`}>
                {currentLevel}
              </span>
              <code>{line}</code>
            </div>
          )
        })}
      </div>
    ) : (
      <div className="empty-state">
        <Terminal size={30}/>
        <strong>{lines.length ? 'No matching log entries' : 'No centralized log entries'}</strong>
        <p>
          {lines.length
            ? 'Try changing your search text or filters.'
            : 'The log endpoint is reachable, but no readable entries were returned.'}
        </p>
        <div className="code-note">{logs?.file || '/var/log/sentinelmesh/centralized.log'}</div>
      </div>
    )}

    {logs?.checked_at && (
      <p className="muted-note">
        Last log check: {date(logs.checked_at)} · Automatic refresh every 5 seconds.
      </p>
    )}
  </Panel>
}

function Infrastructure({ infrastructure, backend, nodes }) {
  const components = infrastructure?.components || []
  const up = components.filter(c => String(c.status).toUpperCase() === 'UP').length
  const down = components.filter(c => String(c.status).toUpperCase() === 'DOWN').length
  return <>
    <div className="stats-grid compact">
      <StatCard label="Components online" value={`${up}/${components.length}`} note="Live service checks" icon={CheckCircle2} color="green"/>
      <StatCard label="Components down" value={down} note="Require investigation" icon={AlertTriangle} color="orange"/>
      <StatCard label="Monitored nodes" value={nodes.length} note="Registered monitoring agents" icon={Server} color="blue"/>
    </div>
    <Panel title="Platform components" subtitle="Live checks from the SentinelMesh backend" action={<span className={`pill ${backend === 'online' ? 'green' : 'warning'}`}>{backend === 'online' ? 'API CONNECTED' : backend.toUpperCase()}</span>}>
      {components.length
        ? <div className="component-list">{components.map((component, index) => {
            const status = String(component.status || 'UNKNOWN').toUpperCase()
            const ok = status === 'UP'
            return <div className="component-row" key={`${component.name}-${index}`}>
              <span className={`component-icon ${ok ? '' : 'offline'}`}><Database size={18}/></span>
              <div><strong>{component.name}</strong><small>{component.detail || component.check || 'Health status'}</small></div>
              <span className={`pill ${ok ? 'green' : status === 'DOWN' ? 'red' : 'warning'}`}>{status}</span>
            </div>
          })}</div>
        : <Empty text="Waiting for live infrastructure checks from the backend"/>}
      <p className="muted-note">{infrastructure?.checked_at ? `Last checked: ${date(infrastructure.checked_at)} · ` : ''}Statuses are based on live service, database and HTTP probes.</p>
    </Panel>
  </>
}

function SettingsPage() {
  return <Panel title="Application configuration" subtitle="Current frontend connection settings"><div className="settings-list"><div><span>Application</span><strong>SentinelMesh Control Center</strong></div><div><span>Frontend</span><strong>React + Vite</strong></div><div><span>Backend API</span><strong>http://127.0.0.1:8080</strong></div><div><span>API communication</span><strong>Vite development proxy</strong></div><div><span>Refresh interval</span><strong>5 seconds</strong></div><div><span>Data source</span><strong>Spring Boot REST API</strong></div></div><div className="info-note"><CircleHelp size={17}/> Settings are informational. Backend security and recovery policies are not configurable from this dashboard.</div></Panel>
}

function Empty({ text }) { return <div className="empty-inline"><CircleDot size={18}/>{text}</div> }

export default App
