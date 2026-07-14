import axios from 'axios';

const api = axios.create({
  baseURL: '/api',
  timeout: 300000,  // Agent 执行可能很长
});

export default api;

// Agent API
export async function executeAgent(agentType: string, input: string, options?: Record<string, unknown>) {
  const { data } = await api.post('/agent/execute', { agentType, input, options });
  return data;
}

export async function orchestrateAgents(task: string, agentTypes: string[]) {
  const { data } = await api.post('/agent/orchestrate', { task, agentTypes });
  return data;
}

export async function getAgentTypes() {
  const { data } = await api.get('/agent/types');
  return data.types;
}

export async function getAgentMetrics() {
  const { data } = await api.get('/agent/metrics');
  return data;
}

// Knowledge API
export async function ingestKnowledge(name: string, content: string, metadata?: Record<string, unknown>) {
  const { data } = await api.post(`/knowledge/${name}/ingest`, { content, metadata });
  return data;
}

export async function searchKnowledge(name: string, query: string, topK = 5, threshold = 0.1) {
  const { data } = await api.get(`/knowledge/${name}/search`, { params: { query, topK, threshold } });
  return data;
}

export async function listKnowledgeBases() {
  const { data } = await api.get('/knowledge');
  return data;
}

// Tool API
export async function listTools() {
  const { data } = await api.get('/tools');
  return data;
}

// Eval API
export async function runEval(dataset: Array<{input: string, expectedOutput: string, expectedTools: string[]}>, agentType: string, concurrency = 4) {
  const { data } = await api.post('/eval/run', { dataset, agentType, concurrency });
  return data;
}

export async function compareEval(dataset: Array<{input: string, expectedOutput: string}>, agentTypeA: string, agentTypeB: string) {
  const { data } = await api.post('/eval/compare', { dataset, agentTypeA, agentTypeB });
  return data;
}
