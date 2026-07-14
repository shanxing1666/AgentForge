import { useState } from 'react'
import { Card, Input, Button, Typography, Space, Row, Col, Spin, Tag, Divider } from 'antd'
import { BookOutlined, SearchOutlined, PlusOutlined } from '@ant-design/icons'
import ReactMarkdown from 'react-markdown'
import { ingestKnowledge, searchKnowledge, listKnowledgeBases } from '../api/client'

export default function KnowledgeManager() {
  const [kbName, setKbName] = useState('default')
  const [content, setContent] = useState('')
  const [query, setQuery] = useState('')
  const [results, setResults] = useState<any>(null)
  const [loading, setLoading] = useState(false)

  const handleIngest = async () => {
    if (!content.trim()) return
    setLoading(true)
    try { await ingestKnowledge(kbName, content) }
    finally { setLoading(false) }
  }

  const handleSearch = async () => {
    if (!query.trim()) return
    setLoading(true)
    try { setResults(await searchKnowledge(kbName, query)) }
    finally { setLoading(false) }
  }

  return (
    <div>
      <Typography.Title level={3}>知识库管理</Typography.Title>

      <Row gutter={16}>
        <Col span={12}>
          <Card title="摄入知识" extra={<Tag color="blue">知识库: {kbName}</Tag>}>
            <Space direction="vertical" style={{ width: '100%' }}>
              <Input placeholder="知识库名称" value={kbName} onChange={e => setKbName(e.target.value)} />
              <Input.TextArea
                placeholder="输入知识内容... 例如：AgentForge 是一个企业级 AI Agent 平台，支持 ReAct、Plan-Execute、Reflection 三种 Agent 模式..."
                value={content}
                onChange={e => setContent(e.target.value)}
                rows={8}
              />
              <Button type="primary" icon={<PlusOutlined />} loading={loading} onClick={handleIngest}>摄入知识</Button>
            </Space>
          </Card>
        </Col>

        <Col span={12}>
          <Card title="知识检索">
            <Space direction="vertical" style={{ width: '100%' }}>
              <Input.Search
                placeholder="搜索知识..."
                value={query}
                onChange={e => setQuery(e.target.value)}
                onSearch={handleSearch}
                enterButton={<SearchOutlined />}
                loading={loading}
              />
              <Divider>检索结果</Divider>
              {!results ? (
                <Typography.Text type="secondary">输入查询关键词后点击搜索</Typography.Text>
              ) : (
                <Space direction="vertical" style={{ width: '100%' }}>
                  <Tag>共找到 {results.count} 条相关信息</Tag>
                  {results.results?.map((r: any, i: number) => (
                    <Card key={i} size="small" styles={{ body: { maxHeight: 200, overflow: 'auto' } }}>
                      <Tag color="green">相关度: {(r.relevanceScore * 100).toFixed(1)}%</Tag>
                      <ReactMarkdown>{r.content?.slice(0, 300)}</ReactMarkdown>
                    </Card>
                  ))}
                </Space>
              )}
            </Space>
          </Card>
        </Col>
      </Row>
    </div>
  )
}

