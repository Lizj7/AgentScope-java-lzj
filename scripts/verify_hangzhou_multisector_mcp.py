#!/usr/bin/env python3
"""Verify live synthetic portfolio and hypothetical paths, without starting a model run."""
import json
from decimal import Decimal
from verify_bank_credit_mcp import McpClient, ROOT


def main():
    manifest = json.loads((ROOT / 'scripts/sql/hangzhou_multisector_manifest.json').read_text())
    codes = manifest['customer_codes']
    checks = {}
    with McpClient('risk-exposures') as client:
        for date in manifest['dates']:
            result = client.screen(manifest['bank_code'], codes, date)
            assert len(result['bank_customer_codes']) == 100
            assert len(result['credit_customer_codes']) == 98
            assert result['snapshot_status'] == 'partial' and result['is_simulated'] is True
            actual = {row['currency']: row for row in result['amounts_by_currency']}
            for currency, totals in manifest['expected_totals'][date].items():
                for field, amount in totals.items():
                    value = (sum((Decimal(str(r['granted_limit'])) for c in result['candidates']
                        for r in c['records'] if r['currency'] == currency), Decimal(0))
                        if field == 'granted_limit' else Decimal(str(actual[currency][field])))
                    assert value == Decimal(amount), (date, currency, field)
                assert actual[currency]['amounts_complete'] is False
            assert sum(len(c['records']) for c in result['candidates']) == 195
            assert all(c['identity_records'][0]['industry_code'] for c in result['candidates'])
            assert all(r['risk_metadata'] for c in result['candidates'] for r in c['records'])
            checks[date] = result
        assert client.screen('OTHER_BANK', codes, '2026-09-30')['credit_customer_codes'] == []
        assert client.screen(manifest['bank_code'], codes, '2026-09-29')['credit_customer_codes'] == []
        for sector in manifest['sectors']:
            result = client.screen(manifest['bank_code'],
                [sector['real_subject_code'], sector['bridge_code'], sector['core_code']], '2026-09-30')
            assert result['credit_customer_codes'] == [sector['core_code']]
            assert result['candidates'][0]['is_bank_customer'] is None
            assert result['candidates'][1]['is_bank_customer'] is None
        aggregate = client.call('aggregate_risk_exposure', customers=['SIM_HZ_CHIP_SUPPLIER'])
        assert aggregate['totals'] is None
        assert {(r['as_of_date'], r['currency']) for r in aggregate['amounts_by_date_and_currency']} == {
            ('2026-09-30', 'USD'), ('2026-10-01', 'USD')}
    with McpClient('business-fund-relations') as client:
        paths = []
        for sector in manifest['sectors']:
            search = client.call('search_business_entities', keyword=sector['real_news_subject'])
            assert sector['real_subject_code'] in json.dumps(search, ensure_ascii=False)
            path = client.call('get_business_relation_path', source_customer=sector['real_subject_code'],
                               target_customer=sector['core_code'], max_depth=3)
            assert len(path['edges']) == 2 and len(path['path']) == 3
            assert all(edge['is_simulated'] for edge in path['edges'])
            paths.append(path)
        checks['hypothetical_paths'] = paths
    output = ROOT / 'data/hangzhou-multisector-mcp-verification.json'
    output.write_text(json.dumps(checks, ensure_ascii=False, indent=2, default=str) + '\n')
    print('PASS: 24 real news anchors + hypothetical two-edge paths; 100 simulated customers, 98 positive credit customers per date.')
    print('PASS: 195 facilities per date; exact CNY/USD totals, bank/date isolation, profiles and risk metadata.')
    print('No Agent or model task started; complete bank coverage remains unverified.')


if __name__ == '__main__':
    main()
