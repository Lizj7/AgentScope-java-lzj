const subjectKeys = [
  'subject_candidates', 'primary_subject_candidates', 'primary_subjects', 'subject_entities',
];
const companyKeys = [
  'related_companies', 'related_candidates', 'related_customer_candidates',
  'related_entity_candidates', 'company_candidates',
];
const relationKeys = ['relation_candidates', 'relations', 'relationship_candidates'];
const pathKeys = ['relation_paths', 'relationship_paths', 'paths'];

function isRecord(value) {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

function items(value) {
  return Array.isArray(value) ? value.filter(isRecord).map((item) => ({ ...item })) : [];
}

function firstItems(data, keys) {
  for (const key of keys) {
    if (Array.isArray(data[key]) && data[key].length) {
      return items(data[key]);
    }
  }
  return [];
}

export function reviewText(item, keys, fallback = '') {
  if (!isRecord(item)) return fallback;
  for (const key of Array.isArray(keys) ? keys : [keys]) {
    const value = item[key];
    if (value !== undefined && value !== null && typeof value !== 'object' && String(value).trim()) {
      return String(value).trim();
    }
  }
  return fallback;
}

export function customerCode(item) {
  return reviewText(item, ['customer_code', 'code', 'id']);
}

export function customerName(item) {
  return reviewText(item, ['customer_name', 'name', 'entity_name']);
}

export function candidateKey(item, index) {
  return customerCode(item) || customerName(item) || `candidate-${index}`;
}

function endpoint(item, side) {
  const prefix = side === 'from'
    ? ['source_customer_name', 'source_name', 'source']
    : ['target_customer_name', 'target_name', 'target'];
  const nested = item[side];
  const name = reviewText(
    item,
    prefix,
    isRecord(nested)
      ? reviewText(nested, ['customer_name', 'name'])
      : typeof nested === 'string'
        ? nested
        : ''
  );
  const code = reviewText(
    item,
    side === 'from'
      ? ['source_customer_code', 'source_code']
      : ['target_customer_code', 'target_code'],
    isRecord(nested) ? reviewText(nested, 'code') : ''
  );
  return { customer_name: name, customer_code: code };
}

function candidate(item, defaultType) {
  const value = typeof item === 'string' ? { customer_name: item } : item;
  return {
    customer_code: customerCode(value),
    customer_name: customerName(value),
    candidate_type: reviewText(value, ['candidate_type', 'type'], defaultType),
    description: reviewText(value, ['description', 'reason', 'evidence', 'role']),
  };
}

function candidateItems(value, defaultType) {
  return Array.isArray(value)
    ? value
      .filter((item) => isRecord(item) || typeof item === 'string')
      .map((item) => ({ ...candidate(item, defaultType) }))
      .filter((item) => customerCode(item) || customerName(item))
    : [];
}

function firstCandidates(payload, keys, type) {
  for (const key of keys) {
    if (Array.isArray(payload[key]) && payload[key].length) {
      return candidateItems(payload[key], type);
    }
  }
  return [];
}

function canonicalRelation(item) {
  const number = (key) => (typeof item[key] === 'number' ? item[key] : 0);
  const from = endpoint(item, 'from');
  const to = endpoint(item, 'to');
  return {
    source_customer_code: customerCode(from),
    source_customer_name: customerName(from),
    target_customer_code: customerCode(to),
    target_customer_name: customerName(to),
    relation_type: reviewText(item, ['relation_type', 'type']),
    evidence: reviewText(item, ['evidence', 'description']),
    customer_code: reviewText(item, 'customer_code'),
    customer_name: reviewText(item, 'customer_name'),
    direction: reviewText(item, 'direction'),
    risk_weight: number('risk_weight'),
    confidence: number('confidence'),
  };
}

export function isSimulatedPayload(payload) {
  const nestedSimulated = (value) => {
    if (Array.isArray(value)) {
      return value.some(nestedSimulated);
    }
    if (!isRecord(value)) {
      return false;
    }
    return value.is_simulated === true || Object.values(value).some(nestedSimulated);
  };
  return (
    nestedSimulated(payload) ||
    reviewText(payload, ['evidence_notice', 'dataset_notice']).includes('模拟')
  );
}

export function parseRelationshipReview(requestJson) {
  if (!isRecord(requestJson)) return null;
  const payload = isRecord(requestJson.data) ? requestJson.data : requestJson;
  if (
    requestJson.interaction_type &&
    requestJson.interaction_type !== 'customer_relation_confirmation'
  ) {
    return null;
  }
  if (requestJson.schema_version !== undefined && requestJson.schema_version !== 1) {
    return null;
  }
  const subjects = firstCandidates(payload, subjectKeys, 'subject');
  if (!subjects.length && isRecord(payload.subject)) {
    subjects.push(...candidateItems([payload.subject], 'subject'));
  }
  const search = isRecord(payload.target_institution_search)
    ? payload.target_institution_search
    : {};
  if (!subjects.length && Array.isArray(search.queries) && search.queries.length) {
    subjects.push({
      ...candidate(String(search.queries[0]), 'subject'),
      description: '由目标机构检索条件生成，客户编码待人工确认',
    });
  }
  const relations = firstItems(payload, relationKeys).map((item) => ({
    ...canonicalRelation(item),
  }));
  let companies = firstCandidates(payload, companyKeys, 'related');
  if (!companies.length) {
    companies = candidateItems(payload.candidates, 'related');
  }
  companies.push(
    ...candidateItems(payload.evergrande_candidates, 'scope'),
    ...candidateItems(payload.industry_peers, 'industry_peer')
  );
  const seen = new Set();
  companies = companies.filter((item, index) => {
    const key = candidateKey(item, index);
    if (seen.has(key)) return false;
    seen.add(key);
    return true;
  });
  if (
    !subjects.length &&
    !companies.length &&
    !isBlockedReview(requestJson) &&
    !reviewIssues(requestJson).gaps.length
  ) {
    return null;
  }
  return {
    payload: { ...payload },
    subjects,
    companies,
    relations,
    paths: firstItems(payload, pathKeys),
    simulated: isSimulatedPayload(payload),
  };
}

const noMatchCodes = new Set([
  'no_match',
  'no_relation_path',
  'no_business_relation_path',
  'no_exposure_records',
  'entity_not_found',
]);
const pathTools = new Set(['get_relation_path', 'get_business_relation_path']);
const legacyEmptyPath = /^(?:[^\r\n]*?\s)?(?:限定)?深度[0-9]*内未找到(?:业务\/资金|尽调)?关系路径[。.]?$/;

function isNoMatch(issue) {
  const code = reviewText(issue, 'code').toLowerCase();
  if (code) {
    return noMatchCodes.has(code);
  }
  const tool = reviewText(issue, ['tool', 'name']).split('__').at(-1);
  return pathTools.has(tool) && legacyEmptyPath.test(reviewText(issue, ['message', 'error']));
}

export function reviewIssues(requestJson) {
  if (!isRecord(requestJson)) {
    return { failures: [], gaps: [], emptyLookupsOnly: false };
  }
  const payload = isRecord(requestJson.data) ? requestJson.data : requestJson;
  const reported = items(payload.tool_errors);
  return {
    failures: reported.filter((issue) => !isNoMatch(issue)),
    gaps: [...items(payload.data_gaps), ...reported.filter(isNoMatch)],
    emptyLookupsOnly: reported.length > 0 && reported.every(isNoMatch),
  };
}

export function isBlockedReview(requestJson) {
  if (!isRecord(requestJson)) return false;
  const payload = isRecord(requestJson.data) ? requestJson.data : requestJson;
  const { failures, emptyLookupsOnly } = reviewIssues(requestJson);
  return (
    failures.length > 0 ||
    (!emptyLookupsOnly &&
      (payload.stage_blocked === true || payload.status === 'stage_blocked'))
  );
}

function endpointMatches(relation, side, accepted) {
  const value = endpoint(relation, side);
  const token = customerCode(value) || customerName(value);
  return Boolean(token && accepted.has(token));
}

export function buildReviewResponse(data, excludedKeys, selectedSubjectIndex, action, comment) {
  if (action === 'retry') {
    return { schema_version: 1, action, comment };
  }
  const confirmedSubject = candidate(
    data.subjects[selectedSubjectIndex] ?? data.subjects[0] ?? {},
    'subject'
  );
  if (!confirmedSubject.customer_code && !confirmedSubject.customer_name) {
    throw new Error('请填写分析主体名称或编码');
  }
  const relatedCompanies = data.companies
    .filter((company, index) => !excludedKeys.has(candidateKey(company, index)))
    .map((item) => candidate(item, 'related'));
  const excludedCompanies = data.companies
    .filter((company, index) => excludedKeys.has(candidateKey(company, index)))
    .map((company) => ({
      customer_code: customerCode(company),
      customer_name: customerName(company),
      candidate_type: reviewText(company, 'candidate_type', 'excluded'),
      description: '人工审核排除',
    }));
  const accepted = new Set();
  for (const item of [confirmedSubject, ...relatedCompanies]) {
    if (item.customer_code) accepted.add(item.customer_code);
    if (item.customer_name) accepted.add(item.customer_name);
  }
  const confirmedRelations = data.relations
    .filter((relation) => {
      const from = endpoint(relation, 'from');
      const to = endpoint(relation, 'to');
      if (
        !customerCode(from) &&
        !customerName(from) &&
        !customerCode(to) &&
        !customerName(to)
      ) {
        return accepted.has(customerCode(relation) || customerName(relation));
      }
      return endpointMatches(relation, 'from', accepted) && endpointMatches(relation, 'to', accepted);
    })
    .map(canonicalRelation);
  const confirmedCustomers = [confirmedSubject, ...relatedCompanies]
    .map((item) => item.customer_code || item.customer_name)
    .filter(Boolean);
  const confirmedData = {
    confirmed_subject: confirmedSubject,
    subject_candidates: data.subjects.map((item) => candidate(item, 'subject')),
    related_companies: relatedCompanies,
    excluded_companies: excludedCompanies,
    confirmed_relations: confirmedRelations,
    confirmed_customers: confirmedCustomers,
    confirmed: true,
    include_creditor_banks: false,
    include_industry_peers: relatedCompanies.some(
      (company) => company.candidate_type === 'industry_peer'
    ),
    accept_simulated_data: data.simulated,
    notes: comment,
  };
  return { schema_version: 1, action, confirmed_data: confirmedData, comment };
}
