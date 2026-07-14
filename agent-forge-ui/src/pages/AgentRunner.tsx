import { useState } from 'react'
import { Card, Select, Input, Button, Typography, Space, Spin, Tag, Divider } from 'antd'
import { RobotOutlined, ThunderboltOutlined, TeamOutlined } from '@ant-design/icons'
import ReactMarkdown from 'react-markdown'
import { executeAgent, orchestrateAgents } from '../api/client'

export default function AgentRunner() {
  const [agentType, setAgentType] = useState('react')
  const [input, setInput] = useState('')
  const [loading, setLoading] = useState(false)
  const [result, setResult] = useState<any>(null)
  const [mode, setMode] = useState<'single' | 'orchestrate'>('single')

  const runAgent = async () => {
    if (!input.trim()) return
    setLoading(true); setResult(null)
    try {
      const res = mode === 'single'
        ? await executeAgent(agentType, input)
        : await orchestrateAgents(input, ['react', 'plan_execute', 'reflection'])
      setResult(res)
    } finally { setLoading(false) }
  }

  return (
    <div>
      <Typography.Title level={3}>Agent 执行中心</Typography.Title>

      <Card>
        <Space direction="vertical" style={{ width: '100%' }} size="middle">
          <Space>
            <Button type={mode === 'single' ? 'primary' : 'default'} icon={<RobotOutlined />} onClick={() => setMode('single')}>单 Agent</Button>
            <Button type={mode === 'orchestrate' ? 'primary' : 'default'} icon={<TeamOutlined />} onClick={() => setMode('orchestrate')}>多 Agent 编排</Button>
          </Space>

          {mode === 'single' && (
            <Select value={agentType} onChange={setAgentType} style={{ width: 200 }}>
              <Select.Option value="react">ReAct Agent</Select.Option>
              <Select.Option value="plan_execute">Plan-Execute Agent</Select.Option>
              <Select.Option value="reflection">Reflection Agent</Select.Option>
            </Select>
          )}

          <Input.TextArea
            value={input}
            onChange={e => setInput(e.target.value)}
            placeholder="输入你的任务... 例如：帮我分析2024年AI Agent领域的技术发展趋势"
            rows={4}
          />

          <Button type="primary" size="large" icon={<ThunderboltOutlined />} loading={loading} onClick={runAgent}>
            执行 Agent
          </Button>
        </Space>
      </Card>

      {loading && <Spin size="large" style={{ display: 'block', marginTop: 24 }} />}

      {result && (
        <Card title="执行结果" style={{ marginTop: 16 }}>
          <Space style={{ marginBottom: 12 }}>
            <Tag color={result.success ? 'green' : 'red'}>{result.success ? '成功' : '失败'}</Tag>
            <Tag>延迟: {result.latencyMs}ms</Tag>
            <Tag>TraceID: {result.traceId?.slice(0, 8)}</Tag>
          </Space>

          <Divider>输出</Divider>
          <div style={{ background: '#fafafa', padding: 16, borderRadius: 8, maxHeight: 400, overflow: 'auto' }}>
            <ReactMarkdown>{result.output || '无输出'}</ReactMarkdown>
          </div>

          {result.subResults && (
            <>
              <Divider>子 Agent 结果</Divider>
              {result.subResults.map((r: any, i: number) => (
                <Card key={i} size="small" style={{ marginBottom: 8 }}>
                  <Tag color={r.success ? 'green' : 'red'}>{r.success ? '完成' : '失败'}</Tag>
                  <ReactMarkdown>{r.output?.slice(0, 500)}</ReactMarkdown>
                </Card>
              ))}
            </>
          )}
        </Card>
      )}
    </div>
  )
}
