import { describe, expect, it } from 'vitest'
import { buildReviewResponse, parseRelationshipReview } from './review'
describe('relationship review', () => {
  it('supports aliases without inventing companies absent from the Java request', () => {
    const parsed = parseRelationshipReview({
      data: {
        primary_subjects: [{ code: 'A', name: '主体' }],
        relationship_candidates: [{
            source_code: 'A', source_name: '主体', target_code: 'B', target_name: '企业乙',
          }],
      },
    })
    expect(parsed?.subjects).toHaveLength(1)
    expect(parsed?.companies).toEqual([])
    expect(parsed?.relations[0]).toMatchObject({ target_customer_code: 'B', target_customer_name: '企业乙' })
  })
  it('filters relations and includes simulated-data acceptance', () => {
    const parsed = parseRelationshipReview({
      subject_candidates: [{ customer_code: 'A', customer_name: '主体' }],
      related_companies: [
        { customer_code: 'B', customer_name: '企业乙' },
        { customer_code: 'C', customer_name: '企业丙' },
      ],
      relations: [
        { from: { code: 'A' }, to: { code: 'B' } },
        { from: { code: 'A' }, to: { code: 'C' } },
      ],
      is_simulated: true,
    })
    const result = buildReviewResponse(parsed, new Set(['C']), 0, 'amended', '排除企业丙')
    if (result.action === 'retry')
      throw new Error('unexpected retry')
    const confirmed = result.confirmed_data
    expect(confirmed.confirmed_relations).toHaveLength(1)
    expect(confirmed.accept_simulated_data).toBe(true)
    expect(result.schema_version).toBe(1)
  })
  it('does not treat a false is_simulated field as simulated data', () => {
    const parsed = parseRelationshipReview({
      schema_version: 1,
      interaction_type: 'customer_relation_confirmation',
      data: {
        subject_candidates: [{ customer_code: 'A', customer_name: '主体' }],
        related_companies: [],
        relation_candidates: [],
        is_simulated: false,
      },
    })
    expect(parsed?.simulated).toBe(false)
  })
  it('emits the stable versioned response contract', () => {
    const parsed = parseRelationshipReview({
      data: {
        subject_candidates: [{ customer_code: 'A', customer_name: '主体' }],
        related_companies: [{
            customer_code: 'B', customer_name: '企业乙', candidate_type: 'industry_peer',
          }],
      },
    })
    const result = buildReviewResponse(parsed, new Set(), 0, 'confirmed', '同意')
    if (result.action === 'retry')
      throw new Error('unexpected retry')
    const confirmed = result.confirmed_data
    expect(result).toMatchObject({ schema_version: 1, action: 'confirmed', comment: '同意' })
    expect(confirmed).toMatchObject({
      include_industry_peers: true,
      include_creditor_banks: false,
      notes: '同意',
    })
    expect(confirmed).not.toHaveProperty('prompt')
  })
})
import fixture from '../test/fixtures/customer-relation-v1.json'
import { isBlockedReview, reviewIssues } from './review'
describe('Java v1 compatibility', () => {
  it('matches the response consumed by the Java normalizer, including explicit empty arrays', () => {
    const parsed = parseRelationshipReview(fixture.request)
    expect(buildReviewResponse(parsed, new Set(['B']), 0, 'excluded', '排除同业')).toEqual(fixture.response)
  })
  it('emits retry without confirmation data for an empty blocked stage', () => {
    const request = { data: { stage_blocked: true, tool_errors: [] } }
    expect(isBlockedReview(request)).toBe(true)
    expect(buildReviewResponse(parseRelationshipReview(request), new Set(), 0, 'retry', '重试'))
      .toEqual({ schema_version: 1, action: 'retry', comment: '重试' })
  })
  it('treats tool errors as blocking even without a stage flag', () => {
    expect(isBlockedReview({ data: { tool_errors: [{ tool: 'lookup', message: '失败' }] } })).toBe(true)
    expect(isBlockedReview({ data: { stage_blocked: false, tool_errors: [] } })).toBe(false)
  })
  it('normalizes legacy string candidates, aliases, deduplication and simulated evidence', () => {
    const parsed = parseRelationshipReview({ data: {
        subject: { id: 'A', entity_name: '主体', is_simulated: true },
        candidates: ['公司'], industry_peers: ['公司', '同业'],
        dataset_notice: '真实数据',
      } })
    expect(parsed.subjects[0]).toMatchObject({ customer_code: 'A', customer_name: '主体' })
    expect(parsed.companies).toHaveLength(2)
    expect(parsed.simulated).toBe(true)
    expect(parseRelationshipReview({ data: { subject_candidates: ['主体'], dataset_notice: '真实数据' } })?.simulated).toBe(false)
  })
  it('retains Java single-customer relations only for accepted companies', () => {
    const parsed = parseRelationshipReview({ data: {
        subject: { code: 'A', name: '主体' }, candidates: [{ code: 'B', name: '企业' }],
        relation_candidates: [{ customer_code: 'B', customer_name: '企业', direction: 'B→A', relation_type: 'SUPPLIER_TO', risk_weight: 0.8 }],
      } })
    const included = buildReviewResponse(parsed, new Set(), 0, 'confirmed', '')
    const excluded = buildReviewResponse(parsed, new Set(['B']), 0, 'amended', '')
    if (included.action === 'retry' || excluded.action === 'retry')
      throw new Error('unexpected retry')
    expect(included.confirmed_data.confirmed_relations[0]).toMatchObject({ customer_code: 'B', direction: 'B→A', risk_weight: 0.8 })
    expect(excluded.confirmed_data.confirmed_relations).toEqual([])
  })
  it('uses target queries as a subject fallback and rejects unrelated interaction types', () => {
    expect(parseRelationshipReview({ data: { target_institution_search: { queries: ['银行'] } } })?.subjects[0])
      .toMatchObject({ customer_name: '银行', candidate_type: 'subject' })
    expect(parseRelationshipReview({ ...fixture.request, interaction_type: 'other' })).toBeNull()
  })
})

describe('empty lookups versus operational failures', () => {
  it('moves legacy path absence to evidence gaps and clears the derived block', () => {
    const request = { data: { stage_blocked: true, tool_errors: [
      { tool: 'get_relation_path', message: 'HANGZHOU_BANK -> EVERGRANDE 深度4内未找到关系路径' },
      { tool: 'get_business_relation_path', message: '限定深度内未找到尽调关系路径' },
    ] } }
    expect(isBlockedReview(request)).toBe(false)
    expect(reviewIssues(request).gaps).toHaveLength(2)
    expect(reviewIssues(request).failures).toEqual([])
  })
  it('does not hide explicit timeouts, unknown errors, or an independent stage block', () => {
    const request = { data: { tool_errors: [
      { tool: 'get_relation_path', code: 'timeout', message: '深度4内未找到关系路径' },
      { tool: 'get_relation_path', code: 'no_relation_path', message: '无匹配' },
      { tool: 'lookup', message: '未知失败' },
    ] } }
    expect(isBlockedReview(request)).toBe(true)
    expect(reviewIssues(request).failures).toHaveLength(2)
    expect(reviewIssues(request).gaps).toHaveLength(1)
    expect(isBlockedReview({ data: { stage_blocked: true, data_gaps: [{ code: 'no_match' }] } })).toBe(true)
  })
})
