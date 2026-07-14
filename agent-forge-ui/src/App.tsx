import { useState } from 'react'
import { Routes, Route, useNavigate, useLocation } from 'react-router-dom'
import { Layout, Menu, Typography } from 'antd'
import { RobotOutlined, ThunderboltOutlined, BookOutlined, ToolOutlined, BarChartOutlined, DashboardOutlined } from '@ant-design/icons'
import Dashboard from './pages/Dashboard'
import AgentRunner from './pages/AgentRunner'
import KnowledgeManager from './pages/KnowledgeManager'
import ToolManagerPage from './pages/ToolManager'
import EvalRunner from './pages/EvalRunner'

const { Sider, Content, Header } = Layout

export default function App() {
  const [collapsed, setCollapsed] = useState(false)
  const navigate = useNavigate()
  const location = useLocation()

  const menuItems = [
    { key: '/', icon: <DashboardOutlined />, label: '仪表盘' },
    { key: '/agent', icon: <RobotOutlined />, label: 'Agent 执行' },
    { key: '/knowledge', icon: <BookOutlined />, label: '知识库' },
    { key: '/tools', icon: <ToolOutlined />, label: '工具管理' },
    { key: '/eval', icon: <BarChartOutlined />, label: '评测中心' },
  ]

  return (
    <Layout className="app-layout">
      <Sider collapsible collapsed={collapsed} onCollapse={setCollapsed}>
        <div style={{ height: 48, display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
          <Typography.Text style={{ color: '#fff', fontWeight: 700, fontSize: collapsed ? 14 : 18 }}>
            {collapsed ? 'AF' : 'AgentForge'}
          </Typography.Text>
        </div>
        <Menu
          theme="dark" mode="inline"
          selectedKeys={[location.pathname]}
          items={menuItems}
          onClick={({ key }) => navigate(key)}
        />
      </Sider>
      <Layout>
        <Header style={{ background: '#fff', padding: '0 24px', borderBottom: '1px solid #f0f0f0' }}>
          <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', height: '100%' }}>
            <span style={{ fontSize: 18, fontWeight: 600 }}>企业级 AI Agent 开发与运营平台</span>
            <ThunderboltOutlined style={{ fontSize: 20, color: '#1677ff' }} />
          </div>
        </Header>
        <Content className="app-content">
          <Routes>
            <Route path="/" element={<Dashboard />} />
            <Route path="/agent" element={<AgentRunner />} />
            <Route path="/knowledge" element={<KnowledgeManager />} />
            <Route path="/tools" element={<ToolManagerPage />} />
            <Route path="/eval" element={<EvalRunner />} />
          </Routes>
        </Content>
      </Layout>
    </Layout>
  )
}
