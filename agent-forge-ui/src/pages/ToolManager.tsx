import { useEffect, useState } from 'react'
import { Card, Typography, Table, Tag, Spin } from 'antd'
import { ToolOutlined } from '@ant-design/icons'
import { listTools } from '../api/client'

export default function ToolManagerPage() {
  const [tools, setTools] = useState<any[]>([])
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    listTools()
      .then(data => setTools(data.tools || []))
      .finally(() => setLoading(false))
  }, [])

  const columns = [
    { title: '工具名称', dataIndex: 'name', key: 'name', render: (n: string) => <strong>{n}</strong> },
    { title: '描述', dataIndex: 'description', key: 'description' },
    { title: '类型', dataIndex: 'type', key: 'type', render: (t: string) => <Tag color={t === 'BUILTIN' ? 'green' : 'blue'}>{t}</Tag> },
    { title: '端点', dataIndex: 'endpoint', key: 'endpoint', render: (e: string) => e || '-' },
  ]

  if (loading) return <Spin size="large" style={{ display: 'block', marginTop: 100 }} />

  return (
    <div>
      <Typography.Title level={3}><ToolOutlined /> 工具管理</Typography.Title>
      <Card>
        <Table dataSource={tools} columns={columns} rowKey="name" pagination={false}
          summary={() => (
            <Table.Summary.Row>
              <Table.Summary.Cell index={0}><strong>总计</strong></Table.Summary.Cell>
              <Table.Summary.Cell index={1} colSpan={3}>{tools.length} 个工具已注册</Table.Summary.Cell>
            </Table.Summary.Row>
          )}
        />
      </Card>
    </div>
  )
}
