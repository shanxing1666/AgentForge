import { useEffect, useState } from 'react'
import { Card, Row, Col, Statistic, Typography, Tag, Space, Spin } from 'antd'
import { CheckCircleOutlined, ThunderboltOutlined, ClockCircleOutlined, RobotOutlined } from '@ant-design/icons'
import { getAgentMetrics, getAgentTypes } from '../api/client'

export default function Dashboard() {
  const [metrics, setMetrics] = useState<any>(null)
  const [types, setTypes] = useState<string[]>([])
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    Promise.all([getAgentMetrics(), getAgentTypes()])
      .then(([m, t]) => { setMetrics(m); setTypes(t); })
      .finally(() => setLoading(false))
  }, [])

  if (loading) return <Spin size="large" style={{ display: 'block', marginTop: 100 }} />

  return (
    <div>
      <Typography.Title level={3}>仪表盘</Typography.Title>

      <Row gutter={[16, 16]}>
        <Col span={6}>
          <Card><Statistic title="总执行次数" value={metrics?.totalExecutions ?? 0} prefix={<ThunderboltOutlined />} /></Card>
        </Col>
        <Col span={6}>
          <Card><Statistic title="成功率" value={metrics?.successRate ?? 0} suffix="%" precision={1} prefix={<CheckCircleOutlined />} valueStyle={{ color: '#3f8600' }} /></Card>
        </Col>
        <Col span={6}>
          <Card><Statistic title="总 Token 消耗" value={metrics?.totalTokens ?? 0} prefix={<ThunderboltOutlined />} /></Card>
        </Col>
        <Col span={6}>
          <Card><Statistic title="平均延迟" value={metrics?.avgLatencyMs ?? 0} suffix="ms" prefix={<ClockCircleOutlined />} /></Card>
        </Col>
      </Row>

      <Card title="支持的 Agent 类型" style={{ marginTop: 16 }}>
        <Space>
          {types.map(t => (
            <Tag key={t} color="blue" icon={<RobotOutlined />} style={{ fontSize: 14, padding: '4px 12px' }}>
              {t.toUpperCase()}
            </Tag>
          ))}
        </Space>
      </Card>
    </div>
  )
}
