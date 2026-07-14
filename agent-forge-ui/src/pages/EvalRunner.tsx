import { useState } from 'react'
import { Card, Select, Button, Typography, Space, Table, Tag, Statistic, Row, Col, Spin, Input } from 'antd'
import { BarChartOutlined, SwapOutlined, PlayCircleOutlined } from '@ant-design/icons'
import { runEval, compareEval } from '../api/client'

export default function EvalRunner() {
  const [agentType, setAgentType] = useState('react')
  const [cases, setCases] = useState(DEFAULT_DATASET)
  const [loading, setLoading] = useState(false)
  const [report, setReport] = useState<any>(null)
  const [mode, setMode] = useState<'single' | 'ab'>('single')
  const [agentB, setAgentB] = useState('plan_execute')

  const run = async () => {
    setLoading(true); setReport(null)
    try {
      const res = mode === 'single'
        ? await runEval(cases, agentType)
        : await compareEval(cases, agentType, agentB)
      setReport(res)
    } finally { setLoading(false) }
  }

  return (
    <div>
      <Typography.Title level={3}><BarChartOutlined /> 评测中心</Typography.Title>

      <Card>
        <Space direction="vertical" style={{ width: '100%' }} size="middle">
          <Space>
            <Button type={mode === 'single' ? 'primary' : 'default'} icon={<PlayCircleOutlined />} onClick={() => setMode('single')}>单 Agent 评测</Button>
            <Button type={mode === 'ab' ? 'primary' : 'default'} icon={<SwapOutlined />} onClick={() => setMode('ab')}>A/B 对比</Button>
          </Space>

          <Space>
            <span>Agent: </span>
            <Select value={agentType} onChange={setAgentType} style={{ width: 160 }}>
              <Select.Option value="react">ReAct</Select.Option>
              <Select.Option value="plan_execute">Plan-Execute</Select.Option>
              <Select.Option value="reflection">Reflection</Select.Option>
            </Select>
            {mode === 'ab' && <>
              <span>vs</span>
              <Select value={agentB} onChange={setAgentB} style={{ width: 160 }}>
                <Select.Option value="react">ReAct</Select.Option>
                <Select.Option value="plan_execute">Plan-Execute</Select.Option>
                <Select.Option value="reflection">Reflection</Select.Option>
              </Select>
            </>}
          </Space>

          <Button type="primary" size="large" loading={loading} onClick={run}>运行评测 ({cases.length} cases)</Button>
        </Space>
      </Card>

      {loading && <Spin size="large" style={{ display: 'block', marginTop: 24 }} />}

      {report && mode === 'single' && (
        <Card title="评测报告" style={{ marginTop: 16 }}>
          <Row gutter={16}>
            <Col span={6}><Statistic title="通过率" value={report.passCount} suffix={`/ ${report.totalCases}`} /></Col>
            <Col span={6}><Statistic title="整体分数" value={report.overallScore?.toFixed(1)} suffix="/ 10" /></Col>
            <Col span={6}><Statistic title="准确度" value={report.scores?.accuracy?.toFixed(1)} suffix="/ 10" /></Col>
            <Col span={6}><Statistic title="总延迟" value={report.totalLatencyMs} suffix="ms" /></Col>
          </Row>
          <Table
            style={{ marginTop: 16 }}
            dataSource={report.caseResults || []}
            rowKey={(r: any) => r.input}
            columns={[
              { title: '输入', dataIndex: 'input', key: 'input', ellipsis: true },
              { title: '准确', dataIndex: 'accurate', key: 'accurate', render: (v: boolean) => v ? <Tag color="green">✅</Tag> : <Tag color="red">❌</Tag> },
              { title: '分数', dataIndex: 'score', key: 'score', render: (v: number) => v.toFixed(1) },
              { title: '延迟', dataIndex: 'latencyMs', key: 'latencyMs', render: (v: number) => `${v}ms` },
              { title: 'Tokens', dataIndex: 'tokensUsed', key: 'tokensUsed' },
              { title: '通过', dataIndex: 'pass', key: 'pass', render: (v: boolean) => v ? <Tag color="green">PASS</Tag> : <Tag color="red">FAIL</Tag> },
            ]}
          />
        </Card>
      )}

      {report && mode === 'ab' && report.resultA && report.resultB && (
        <Card title="A/B 对比报告" style={{ marginTop: 16 }}>
          <Row gutter={16}>
            <Col span={12}>
              <Card title={`A: ${report.agentTypeA}`} size="small">
                <Statistic title="整体分数" value={report.resultA.overallScore?.toFixed(1)} suffix="/ 10" />
                <Statistic title="通过数" value={`${report.resultA.passCount}/${report.resultA.totalCases}`} />
                <Statistic title="延迟" value={report.resultA.totalLatencyMs} suffix="ms" />
              </Card>
            </Col>
            <Col span={12}>
              <Card title={`B: ${report.agentTypeB}`} size="small">
                <Statistic title="整体分数" value={report.resultB.overallScore?.toFixed(1)} suffix="/ 10" />
                <Statistic title="通过数" value={`${report.resultB.passCount}/${report.resultB.totalCases}`} />
                <Statistic title="延迟" value={report.resultB.totalLatencyMs} suffix="ms" />
              </Card>
            </Col>
          </Row>
        </Card>
      )}
    </div>
  )
}

const DEFAULT_DATASET = [
  { input: '什么是AI Agent？请简要解释。', expectedOutput: 'AI Agent 人工智能 自主', expectedTools: [] },
  { input: '计算 15 * 8 + 12', expectedOutput: '132', expectedTools: ['calculator'] },
  { input: '现在的日期和时间是什么？', expectedOutput: '时间', expectedTools: ['get_current_time'] },
  { input: '搜索关于Spring AI的最新消息', expectedOutput: 'Spring AI 框架 Java', expectedTools: ['web_search'] },
]
