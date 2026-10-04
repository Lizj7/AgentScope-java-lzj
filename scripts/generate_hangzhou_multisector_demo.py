#!/usr/bin/env python3
"""Deterministic fictional portfolio and explicitly assumed links to real news subjects.

No real bank customer relationship or real adverse event is asserted. Generated SQL
only inserts owned fixture IDs and preserves existing rows when rerun.
"""
import csv
import json
import uuid
from collections import Counter, defaultdict
from decimal import Decimal
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DATASET = 'hangzhou-multisector-v1'
BANK = 'HANGZHOU_BANK'
BANK_NAME = '杭州银行股份有限公司'
DATES = ['2026-09-30', '2026-10-01']
BATCHES = {DATES[0]: '55000000-0000-0000-0000-000000000001',
           DATES[1]: '57000000-0000-0000-0000-000000000001'}
NAMESPACE = uuid.UUID('574858ad-8f13-4082-b230-61a1ddcdb983')
# Code, industry, fictional brand, real news subject, amount scale (million CNY), scenario.
SECTORS = [
 ('RE', '房地产', '云岑', '中国恒大集团', 300, '项目销售下滑、交付延期与供应商应收回款'),
 ('CONSTRUCTION', '建筑基建', '砺川', '中国建筑股份有限公司', 220, '工程停工、工程款拖欠与分包履约'),
 ('AUTO', '汽车', '澄途', '比亚迪股份有限公司', 160, '整车订单变化、质量召回与零部件回款'),
 ('BATTERY', '新能源电池', '熠能', '宁德时代新能源科技股份有限公司', 200, '电池订单变化、原料价格与质保责任'),
 ('SOLAR', '光伏', '晟曜', '隆基绿能科技股份有限公司', 180, '组件降价、产能利用率与库存减值'),
 ('CHIP', '半导体', '澜芯', '中芯国际集成电路制造有限公司', 260, '出口限制、供应中断与设备采购'),
 ('ELECTRONICS', '消费电子', '栖曜', '华为技术有限公司', 120, '终端需求变化、渠道库存与供应商订单'),
 ('PHARMA', '医药', '霁禾', '江苏恒瑞医药股份有限公司', 130, '集采降价、研发结果与销售回款'),
 ('HEALTHCARE', '医疗服务', '沐宁', '爱尔眼科医院集团股份有限公司', 90, '医疗质量、合规事件与诊疗收入'),
 ('FOOD', '食品饮料', '溪谷', '农夫山泉股份有限公司', 80, '食品质量、产品召回与经销商库存'),
 ('AGRI', '农牧养殖', '青穗', '牧原食品股份有限公司', 150, '疫病、农产品价格与饲料成本'),
 ('CHEMICAL', '化工', '瀚青', '万华化学集团股份有限公司', 240, '安全生产、环保处罚与停产'),
 ('STEEL', '钢铁', '砺岳', '宝山钢铁股份有限公司', 230, '钢价下跌、房地产需求与原料采购'),
 ('MINING', '有色矿业', '岳珑', '紫金矿业集团股份有限公司', 250, '矿产价格、境外项目与环境责任'),
 ('TEXTILE', '纺织服装', '棠织', '安踏体育用品有限公司', 70, '海外订单、品牌需求与渠道退货'),
 ('HOME', '家居', '栖木', '顾家家居股份有限公司', 85, '家居需求、经销商收缩与地产传导'),
 ('RETAIL', '商贸零售', '知禾', '永辉超市股份有限公司', 100, '门店关闭、供应商结算与经营现金流'),
 ('EXPORT', '跨境外贸', '远帆', '安克创新科技股份有限公司', 110, '关税、海外准入、汇率与退货'),
 ('LOGISTICS', '物流航运', '航岑', '中远海运控股股份有限公司', 190, '运价变化、航线中断与履约时效'),
 ('TOURISM', '文旅酒店', '晴屿', '中国旅游集团有限公司', 90, '客流减少、旅游事故与酒店入住率'),
 ('EDUCATION', '教育培训', '启澄', '新东方教育科技集团有限公司', 45, '监管变化、预收费退费与收入波动'),
 ('SOFTWARE', '信息软件', '云弈', '用友网络科技股份有限公司', 65, '信息安全、项目交付与客户采购缩减'),
 ('ENVIRONMENT', '环保水务', '清澜', '北京碧水源科技股份有限公司', 140, '水质不达标、项目支付与运营整改'),
 ('ENERGY', '公用能源', '泽曜', '国家电网有限公司', 300, '能源保供、设备故障与工程采购变化'),
]
ROLES = [('CORE', '实业有限公司', 'large'), ('SUPPLIER', '配套材料有限公司', 'medium'),
         ('DISTRIBUTOR', '商贸有限公司', 'small'), ('GROUP', '控股集团有限公司', 'large')]
REGIONS = ['杭州', '宁波', '绍兴', '嘉兴', '湖州', '金华', '台州', '温州', '上海', '苏州', '合肥', '舟山']


def uid(kind, key):
    return str(uuid.uuid5(NAMESPACE, kind + ':' + key))


def literal(value):
    if value is None:
        return 'NULL'
    if isinstance(value, bool):
        return 'TRUE' if value else 'FALSE'
    if isinstance(value, (Decimal, int)):
        return str(value)
    if isinstance(value, (dict, list)):
        value = json.dumps(value, ensure_ascii=False, separators=(',', ':'), default=str)
    if value == '@UTC':
        return 'UTC_TIMESTAMP()'
    return "'" + str(value).replace('\\', '\\\\').replace("'", "''") + "'"


def insert(table, rows):
    if not rows:
        return ''
    columns = list(rows[0])
    assert all(list(row) == columns for row in rows), table
    values = [ '(' + ', '.join(literal(row[col]) for col in columns) + ')' for row in rows ]
    return f"INSERT IGNORE INTO {table}\n(" + ', '.join(columns) + ')\nVALUES\n' + ',\n'.join(values) + ';\n'


def build():
    customers, facilities, exposures, corporate, business = [], [], [], [], []
    summaries, scenarios = [], []
    customer_index = {}
    for i, (sector, industry, brand, real_name, scale, scenario) in enumerate(SECTORS):
        for role, suffix, size in ROLES:
            code = f'SIM_HZ_{sector}_{role}'
            name = f'浙江{brand}{industry}{suffix}（模拟）'
            customer = dict(id=uid('customer', code), bank_code=BANK,
                            bank_customer_id=f'SIM_HZ_MULTI_{sector}_{role}', entity_code=code,
                            customer_name=name, customer_status='active', valid_from='2026-01-01', valid_to=None,
                            source_system='simulation', source_ref=f'{DATASET}:CUSTOMER:{sector}:{role}',
                            simulated=True, synced_at='@UTC', industry_code=sector, industry_name=industry,
                            region_name=REGIONS[i % len(REGIONS)], customer_size=size,
                            credit_rating=['AA', 'A', 'BBB', 'AA'][[r[0] for r in ROLES].index(role)])
            customers.append(customer)
            customer_index[code] = customer
        core, supplier, distributor, group = [customer_index[f'SIM_HZ_{sector}_{r[0]}'] for r in ROLES]
        for child in (core, supplier, distributor):
            corporate.append(dict(id=uid('equity', child['entity_code']),
                source_entity_code=group['entity_code'], source_entity_name=group['customer_name'],
                target_entity_code=child['entity_code'], target_entity_name=child['customer_name'],
                relation_type='EQUITY_HOLDING', relation_direction='directed', ownership_pct=Decimal('70.00'),
                relation_strength=Decimal('0.80'), risk_weight=Decimal('0.65'), confidence=Decimal('0.95'),
                evidence_source='simulation', evidence_ref=f'{DATASET}:模拟股权文件:{sector}',
                valid_from='2026-01-01 00:00:00', valid_to=None, status='active',
                metadata_json={'dataset': DATASET, 'is_simulated': True, 'relationship_is_simulated': True,
                               'industry_code': sector, 'industry_name': industry}))
        real_code = 'EVERGRANDE' if sector == 'RE' else f'REAL_NEWS_{sector}'
        bridge_code = f'SIM_HZ_{sector}_BRIDGE'
        bridge_name = f'{brand}{industry}供应链中介有限公司（非我行模拟节点）'
        def edge(code_a, name_a, code_b, name_b, kind, amount, real=False):
            return dict(id=uid('business', sector + ':' + code_a + ':' + code_b),
                party_a_code=code_a, party_a_name=name_a, party_b_code=code_b, party_b_name=name_b,
                business_relation_type=kind, goods_service_direction='a_to_b', fund_direction='b_to_a',
                amount=amount, currency='CNY', period_start='2026-01-01', period_end='2026-12-31',
                relation_strength=Decimal('0.75'), risk_weight=Decimal('0.60'), confidence=Decimal('0.90'),
                related_party_flag=False, report_id=f'SIM-HZ-MS-{sector}', evidence_page=12,
                evidence_source='simulation', evidence_ref=f'{DATASET}:虚构交易链:{sector}，未经真实关系核验',
                status='active', metadata_json={'dataset': DATASET, 'is_simulated': True,
                    'relationship_is_simulated': True, 'evidence_type': 'simulation_assumption',
                    'requires_relationship_verification': True, 'industry_code': sector, 'industry_name': industry,
                    'source_name_is_real': real, 'source_role': 'real_news_subject' if real else 'fictional_entity',
                    'scenario_topic': scenario, 'source_customer_category': '真实新闻主体' if real else '模拟企业',
                    'target_customer_category': '非我行模拟节点' if code_b == bridge_code else '我行模拟客户'})
        million = Decimal(scale) * 1_000_000
        business += [edge(real_code, real_name, bridge_code, bridge_name, 'SUPPLIER_TO', million * Decimal('.15'), True),
                     edge(bridge_code, bridge_name, core['entity_code'], core['customer_name'], 'SUPPLIER_TO', million * Decimal('.10')),
                     edge(supplier['entity_code'], supplier['customer_name'], core['entity_code'], core['customer_name'], 'SUPPLIER_TO', million * Decimal('.08')),
                     edge(core['entity_code'], core['customer_name'], distributor['entity_code'], distributor['customer_name'], 'SUPPLIER_TO', million * Decimal('.12'))]
        summaries.append({'industry_code': sector, 'industry_name': industry, 'real_news_subject': real_name,
            'real_subject_code': real_code, 'scenario_topic': scenario,
            'core_code': core['entity_code'], 'core_name': core['customer_name'],
            'supplier_code': supplier['entity_code'], 'supplier_name': supplier['customer_name'],
            'distributor_code': distributor['entity_code'], 'distributor_name': distributor['customer_name'],
            'group_code': group['entity_code'], 'group_name': group['customer_name'],
            'bridge_code': bridge_code, 'relationship_basis': 'simulation_assumption'})
        scenarios.append(f'### {industry}\n\n真实新闻主体检索：{real_name}（{real_code}）。\n'
                         f'粘贴新闻：〔请粘贴实际新闻正文、发布日期和来源〕。\n'
                         f'演练传导：真实主体 → {bridge_name} → {core["customer_name"]}，全链为虚构假设。\n'
                         f'关注主题：{scenario}。要求先核验新闻事实，再作模拟客户影响分析；'
                         '缺少真实关系证据时只能给出演练条件结论，不能称已确认真实风险。\n')
        # Each facility has an independent limit: no group-level umbrella duplicated across subsidiaries.
        specs = [ ('CORE', 'LOAN', '流动资金贷款', million, '.60', '.25', '0'),
                  ('CORE', 'UNDRAWN', '备用未提款授信', million * Decimal('.20'), '0', '1', '0'),
                  ('CORE', 'GUARANTEE', '履约保函', million * Decimal('.15'), '0', '0', '.70'),
                  ('SUPPLIER', 'LOAN', '贸易融资', million * Decimal('.25'), '.65', '.20', '0'),
                  ('SUPPLIER', 'GUARANTEE', '付款保函', million * Decimal('.05'), '0', '0', '.80'),
                  ('DISTRIBUTOR', 'LOAN', '应收账款融资', million * Decimal('.12'), '.70', '.15', '0'),
                  ('DISTRIBUTOR', 'UNDRAWN', '循环备用授信', million * Decimal('.04'), '0', '1', '0'),
                  ('GROUP', 'GUARANTEE', '融资保函', million * Decimal('.10'), '0', '0', '.50') ]
        for role, product, product_name, limit, draw_ratio, undrawn_ratio, off_ratio in specs:
            currency = 'USD' if sector in ('EXPORT', 'LOGISTICS', 'CHIP') and role == 'SUPPLIER' else 'CNY'
            if currency == 'USD':
                # Independent fictional USD facility, no FX conversion implied.
                limit = (limit / Decimal('10')).quantize(Decimal('.01'))
            customer = customer_index[f'SIM_HZ_{sector}_{role}']
            for date in DATES:
                drawn = (limit * Decimal(draw_ratio)).quantize(Decimal('.01'))
                undrawn = (limit * Decimal(undrawn_ratio)).quantize(Decimal('.01'))
                off = (limit * Decimal(off_ratio)).quantize(Decimal('.01'))
                if date == DATES[1] and drawn > 0:
                    drawn += limit * Decimal('.02')
                    undrawn -= limit * Decimal('.02')
                overdue = (drawn * Decimal('.08')).quantize(Decimal('.01')) if i % 6 == 0 and role == 'CORE' else Decimal(0)
                risk = 'SUBSTANDARD' if overdue else 'SPECIAL_MENTION' if i % 4 == 0 else 'NORMAL'
                dpd = 60 if overdue else 0
                facility_key = f'SIM-HZ-MS-{sector}-{role}-{product}'
                exposure_id = uid('exposure', facility_key + ':' + date)
                source_ref = f'{DATASET}:FACILITY:{facility_key}:{date}'
                financial_scale = million * {'CORE': Decimal('1'), 'SUPPLIER': Decimal('.3'),
                    'DISTRIBUTOR': Decimal('.15'), 'GROUP': Decimal('1.8')}[role]
                metadata = {'dataset': DATASET, 'is_simulated': True, 'industry_code': sector, 'industry_name': industry,
                    'exposure_id': exposure_id, 'risk_classification': risk, 'days_past_due': dpd,
                    'overdue_amount': str(overdue), 'secured_amount': str((drawn * Decimal('.4')).quantize(Decimal('.01'))),
                    'annual_revenue': str(financial_scale * 5), 'total_assets': str(financial_scale * 8),
                    'total_liabilities': str(financial_scale * 5), 'interest_coverage_ratio': '1.2' if overdue else '3.8',
                    'financials_are_simulated': True, 'amount_basis': 'drawn_plus_available_or_off_balance',
                    'limit_scope': 'independent_facility', 'branch_name': f'{REGIONS[i % len(REGIONS)]}模拟支行'}
                facilities.append(dict(id=uid('facility', facility_key + ':' + date), batch_id=BATCHES[date],
                    customer_id=customer['id'], facility_id=facility_key, facility_status='active',
                    product_type=product_name, currency=currency, granted_limit=limit.quantize(Decimal('.01')),
                    drawn_balance=drawn, undrawn_amount=undrawn, off_balance_amount=off,
                    maturity_date='2027-09-30', source_system='simulation', source_ref=source_ref,
                    simulated=True, synced_at='@UTC', metadata_json=metadata))
                exposures.append(exposure(exposure_id, customer, product_name, currency, drawn, undrawn, off,
                                          overdue, dpd, risk, date, source_ref, metadata))
    # Boundary fixtures stay valid and do not pollute whole-bank integrity checks.
    edges = [('SETTLEMENT', '仅结算', None), ('CLOSED_ZERO', '已结清', 'zero'),
             ('UNDRAWN_ONLY', '纯未提款', 'undrawn'), ('EXPIRED_BALANCE', '到期未清偿', 'expired')]
    for code_suffix, title, kind in edges:
        code = 'SIM_HZ_EDGE_' + code_suffix
        customer = dict(id=uid('customer', code), bank_code=BANK, bank_customer_id='SIM_HZ_MS_EDGE_' + code_suffix,
            entity_code=code, customer_name=f'杭州界点{title}科技有限公司（模拟）', customer_status='active',
            valid_from='2026-01-01', valid_to=None, source_system='simulation', source_ref=DATASET + ':EDGE:' + code_suffix,
            simulated=True, synced_at='@UTC', industry_code='SOFTWARE', industry_name='信息软件', region_name='杭州',
            customer_size='small', credit_rating='BB' if kind == 'expired' else 'A')
        customers.append(customer)
        corporate.append(dict(id=uid('edge-corporate', code), source_entity_code='SIM_HZ_SOFTWARE_GROUP',
            source_entity_name=customer_index['SIM_HZ_SOFTWARE_GROUP']['customer_name'],
            target_entity_code=code, target_entity_name=customer['customer_name'], relation_type='EQUITY_HOLDING',
            relation_direction='directed', ownership_pct=Decimal('60'), relation_strength=Decimal('.8'),
            risk_weight=Decimal('.6'), confidence=Decimal('.95'), evidence_source='simulation',
            evidence_ref=DATASET + ':模拟边界股权', valid_from='2026-01-01 00:00:00', valid_to=None,
            status='active', metadata_json={'dataset': DATASET, 'is_simulated': True, 'boundary_case': code_suffix}))
        if kind is None:
            continue
        for date in DATES:
            drawn = Decimal('3000000') if kind == 'expired' else Decimal(0)
            undrawn = Decimal('8000000') if kind == 'undrawn' else Decimal(0)
            facility_key = 'SIM-HZ-MS-EDGE-' + code_suffix
            exposure_id = uid('exposure', facility_key + ':' + date)
            risk = 'DOUBTFUL' if kind == 'expired' else 'NORMAL'
            source_ref = DATASET + ':EDGE-FACILITY:' + code_suffix
            metadata = {'dataset': DATASET, 'is_simulated': True, 'exposure_id': exposure_id,
                        'boundary_case': code_suffix, 'days_past_due': 120 if kind == 'expired' else 0,
                        'risk_classification': risk}
            facilities.append(dict(id=uid('facility', facility_key + ':' + date), batch_id=BATCHES[date],
                customer_id=customer['id'], facility_id=facility_key,
                facility_status='expired' if kind == 'expired' else 'closed' if kind == 'zero' else 'active',
                product_type=title, currency='CNY', granted_limit=Decimal('10000000'), drawn_balance=drawn,
                undrawn_amount=undrawn, off_balance_amount=Decimal(0), maturity_date='2026-06-01' if kind == 'expired' else '2027-09-30',
                source_system='simulation', source_ref=source_ref, simulated=True, synced_at='@UTC', metadata_json=metadata))
            exposures.append(exposure(exposure_id, customer, title, 'CNY', drawn, undrawn, Decimal(0),
                drawn if kind == 'expired' else Decimal(0), 120 if kind == 'expired' else 0, risk, date, source_ref, metadata))
    assert len(customers) == 100 and len(facilities) == 390
    assert all(f['drawn_balance'] >= 0 and f['undrawn_amount'] >= 0 and f['off_balance_amount'] >= 0 for f in facilities)
    assert all(f['drawn_balance'] + f['undrawn_amount'] <= f['granted_limit'] for f in facilities)
    return customers, facilities, exposures, corporate, business, summaries, scenarios


def exposure(record_id, customer, product, currency, drawn, undrawn, off, overdue, dpd, risk, date, ref, metadata):
    amount = off if off else drawn + undrawn
    provision_ratio = Decimal('.5') if risk == 'DOUBTFUL' else Decimal('.25') if risk == 'SUBSTANDARD' else Decimal('.015')
    return dict(id=record_id, owner_customer_code=BANK, owner_customer_name=BANK_NAME,
        counterparty_customer_code=customer['entity_code'], counterparty_customer_name=customer['customer_name'],
        exposure_type='GUARANTEE' if off else 'CREDIT', instrument_type=product, currency=currency,
        exposure_amount=amount, utilized_amount=drawn, secured_amount=(drawn * Decimal('.4')).quantize(Decimal('.01')),
        overdue_amount=overdue, provision_amount=(drawn * provision_ratio).quantize(Decimal('.01')),
        days_past_due=dpd, maturity_date='2026-06-01' if dpd == 120 else '2027-09-30',
        risk_classification=risk, collateral_type='模拟抵押及保证金' if drawn else '模拟保证',
        confidence=Decimal('.95'), evidence_source='simulation', evidence_ref=ref, as_of_date=date,
        status='active', metadata_json=metadata)


def main():
    customers, facilities, exposures, corporate, business, summaries, scenarios = build()
    batches = [dict(id=BATCHES[DATES[1]], bank_code=BANK, as_of_date=DATES[1], batch_status='completed',
                   customer_data_complete=False, credit_data_complete=False, source_system='simulation',
                   source_ref=DATASET + ':仅模拟组合，不代表全行覆盖', simulated=True, synced_at='@UTC')]
    sql = '-- 全部客户、银行业务、风险分类与财务数据为模拟。现实企业仅为新闻检索主体。\n'
    sql += '-- 真实主体到模拟客户的所有关系均为假设，不代表实际供应链或杭州银行客户关系。\n'
    sql += '-- 先执行银行建表迁移、V0012 和 seed_hangzhou_bank_credit_demo.sql（复用 09-30 批次），再执行本脚本。\n-- 按确定性 UUID 写入，重复执行不覆盖既有数据。\nSTART TRANSACTION;\n\n'
    sql += '\n'.join(insert(t, rows) for t, rows in [('bsg_bank_customer', customers),
        ('bsg_bank_credit_snapshot_batch', batches), ('bsg_bank_credit_facility_snapshot', facilities),
        ('bsg_customer_exposure', exposures), ('bsg_corporate_relation', corporate), ('bsg_business_fund_relation', business)])
    sql += '\nCOMMIT;\n'
    (ROOT / 'scripts/sql/seed_hangzhou_multisector_demo.sql').write_text(sql)
    with (ROOT / 'docs/HANGZHOU_BANK_CUSTOMER_CATALOG.csv').open('w', newline='', encoding='utf-8-sig') as out:
        writer = csv.DictWriter(out, fieldnames=customers[0].keys(), lineterminator='\n')
        writer.writeheader()
        writer.writerows(customers)
    with (ROOT / 'docs/HANGZHOU_MULTISECTOR_CUSTOMERS.csv').open('w', newline='', encoding='utf-8-sig') as out:
        writer = csv.DictWriter(out, fieldnames=summaries[0].keys(), lineterminator='\n')
        writer.writeheader()
        writer.writerows(summaries)
    counts = { 'customers': len(customers), 'facility_snapshots': len(facilities), 'exposures': len(exposures),
              'corporate_relations': len(corporate), 'business_relations': len(business), 'sectors': len(SECTORS) }
    expected = {}
    for date in DATES:
        totals = defaultdict(lambda: {'granted_limit': Decimal(0), 'drawn_balance': Decimal(0),
                                     'undrawn_amount': Decimal(0), 'off_balance_amount': Decimal(0)})
        for facility in facilities:
            if facility['batch_id'] == BATCHES[date]:
                for field in totals[facility['currency']]:
                    totals[facility['currency']][field] += facility[field]
        expected[date] = dict(totals)
    manifest = {'dataset': DATASET, 'bank_code': BANK, 'dates': DATES, 'counts': counts,
                'customer_codes': [c['entity_code'] for c in customers],
                'customer_ids': [c['id'] for c in customers], 'expected_totals': expected,
                'facility_ids': [f['id'] for f in facilities],
                'is_simulated': True, 'relationship_basis': 'simulation_assumption', 'sectors': summaries}
    (ROOT / 'scripts/sql/hangzhou_multisector_manifest.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2,default=str)+'\n')
    table = '| 行业 | 现实新闻主体（不是已确认我行客户） | 模拟核心客户 | 情景关注点 |\n| --- | --- | --- | --- |\n'
    for row in summaries:
        table += f'| {row["industry_name"]} | {row["real_news_subject"]} | {row["core_name"]} | {row["scenario_topic"]} |\n'
    doc = '# 杭州银行跨行业舆情演练数据\n\n'
    doc += '24 个行业、100 个新增虚构客户，96 个行业客户加 4 个边界客户。每个行业包含核心、上游、下游、集团四家客户。\n'
    doc += '使用方式：新建任务，指定杭州银行 HANGZHOU_BANK、授信日期 2026-09-30 或 2026-10-01，粘贴真实新闻正文、来源和发布日期，要求按 v5 流程作模拟客户条件分析。阶段二人工确认关系后再继续。旧 Session 不会自动更新流程。\n'
    doc += '复现数据：先执行现用 DDL/银行迁移、V0012 和原杭州银行种子（建立 09-30 批次），再执行跨行业 SQL；只读核验脚本 verify_hangzhou_multisector_mcp.py 不启动 Agent。\n'
    doc += '真实企业仅供新闻主体检索，相关业务链全为模拟假设，不能证明它们是我行客户或实际交易对手。\n'
    doc += '新增 390 条授信快照、390 条对应通用敞口，76 条股权关系和 96 条业务关系。保留原 4 个客户及原金额。\n'
    doc += '快照日期：2026-09-30、2026-10-01。全部金额、评级、逾期与财务数据均虚构；CNY/USD 分列。\n'
    doc += '批次完整性仍为 false，表示模拟组合而非全行客户清单；没有匹配不能推断我行无风险。\n\n'
    doc += table + '\n完整编码目录见 [CSV](HANGZHOU_MULTISECTOR_CUSTOMERS.csv)。\n\n'
    doc += '## 数据口径\n\n'
    doc += '- 每笔额度为独立合同，不设重复的集团总额度。未提款字段明确给定，额度中还可有不可用部分。\n'
    doc += '- 贷款、备用额度、履约/付款/融资保函分别记录；表外不计为已提款，三类金额不得直接称作贷款余额。\n'
    doc += '- 部分核心企业设为次级、逾期 60 天；边界客户包含到期仍有余额、纯未提款、已结清与仅结算。\n'
    doc += '- 后一日部分贷款提款增加、可用额度减少，支持快照对比；未设置任何真实已发生负面新闻。\n'
    doc += '- 原三家星澜授信客户只在 2026-09-30 原快照中，跨日期不得假定授信相同。\n\n'
    doc += '## 使用新闻排查\n\n'
    doc += '任务注明：杭州银行 HANGZHOU_BANK、授信日期、实际新闻正文和来源，以及“使用模拟组合做情景演练”。\n'
    doc += '先检索真实新闻主体，扩展模拟业务链后筛选我行模拟客户。真实新闻事实与假设关系分开引用。\n'
    doc += '未预置的现实企业可以按行业检索模拟客户作为待审核候选，但同业身份不能替代真实交易或传导证据。\n'
    doc += '最终结论须写“若假设关系成立，可能影响以下模拟客户”；没有真实关系证据不能称已确认我行真实风险。\n\n'
    doc += '\n'.join(scenarios)
    (ROOT / 'docs/HANGZHOU_MULTISECTOR_DEMO.md').write_text(doc)
    print(json.dumps(counts, ensure_ascii=False))


if __name__ == '__main__':
    main()
