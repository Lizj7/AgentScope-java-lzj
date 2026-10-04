#!/usr/bin/env python3
"""Read-only stdio MCP check against configured TiDB; never starts an Agent or model run."""
import json
import selectors
import shutil
import subprocess
import tempfile
import time
from decimal import Decimal
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
JAR = ROOT / 'target/agentscope-platform-java-0.1.0-SNAPSHOT.jar'


class McpClient:
    """Small read-only stdio client shared by live-data checks; never invokes an Agent."""
    def __init__(self, server):
        self.errors = tempfile.TemporaryFile()
        self.proc = subprocess.Popen(
            [shutil.which('java') or 'java', '-jar', str(JAR), '--platform.mcp-server=' + server],
            cwd=ROOT, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=self.errors, text=True, bufsize=1)
        self.selector = selectors.DefaultSelector()
        self.selector.register(self.proc.stdout, selectors.EVENT_READ)
        self.next_id = 0

    def __enter__(self):
        self.send('initialize', {'protocolVersion': '2024-11-05', 'capabilities': {},
                  'clientInfo': {'name': 'bank-credit-read-only-check', 'version': '1.0'}})
        self.send('notifications/initialized', {}, notification=True)
        return self

    def send(self, method, params, notification=False):
        self.next_id += 1
        request = {'jsonrpc': '2.0', 'method': method, 'params': params}
        if not notification:
            request['id'] = self.next_id
        self.proc.stdin.write(json.dumps(request, ensure_ascii=False) + '\n')
        self.proc.stdin.flush()
        if notification:
            return None
        deadline = time.monotonic() + 30
        while time.monotonic() < deadline:
            if not self.selector.select(max(0, deadline - time.monotonic())):
                break
            line = self.proc.stdout.readline()
            if not line:
                raise RuntimeError('MCP server exited before returning a response')
            response = json.loads(line, parse_float=Decimal)
            if response.get('id') == self.next_id:
                if 'error' in response:
                    raise RuntimeError('MCP protocol error: ' + str(response['error']))
                return response['result']
        raise TimeoutError('MCP response timed out')

    def call(self, name, **arguments):
        response = self.send('tools/call', {'name': name, 'arguments': arguments})
        assert response.get('isError') is False, 'MCP returned an operational error'
        return response.get('structuredContent') or json.loads(response['content'][0]['text'], parse_float=Decimal)

    def screen(self, bank, codes, date):
        return self.call('screen_bank_credit_customers', bank_code=bank, customer_codes=codes, as_of_date=date)

    def __exit__(self, *args):
        self.selector.close()
        self.proc.terminate()
        try:
            self.proc.wait(timeout=10)
        except subprocess.TimeoutExpired:
            self.proc.kill()
            self.proc.wait()
        self.errors.close()


def main():
    with McpClient('risk-exposures') as client:
        screen = client.screen
        codes = ['SIM_XINGLAN_AUTO', 'SIM_XINGLAN_GROUP', 'SIM_XINGLAN_EQUIPMENT',
                 'SIM_HZ_SETTLEMENT_ONLY', 'SIM_XINGLAN', 'EVERGRANDE']
        result = screen('HANGZHOU_BANK', codes, '2026-09-30')
        assert result['credit_customer_codes'] == codes[:3]
        assert result['bank_customer_codes'] == codes[:4]
        assert result['snapshot_status'] == 'partial'
        assert result['is_simulated'] is True
        total = result['amounts_by_currency'][0]
        assert total['currency'] == 'CNY'
        assert Decimal(str(total['drawn_balance'])) == Decimal('25000000')
        assert Decimal(str(total['undrawn_amount'])) == Decimal('18250000')
        assert Decimal(str(total['off_balance_amount'])) == Decimal('8750000')
        assert screen('HANGZHOU_BANK', codes, '2026-09-29')['credit_customer_codes'] == []
        assert screen('OTHER_BANK', codes, '2026-09-30')['credit_customer_codes'] == []
        assert result['candidates'][-1]['is_bank_customer'] is None
        output = ROOT / 'data/bank-credit-mcp-verification.json'
        output.parent.mkdir(parents=True, exist_ok=True)
        output.write_text(json.dumps(result, ensure_ascii=False, indent=2, default=str) + '\n')
        print('PASS: live TiDB + packaged stdio MCP; bank/date isolation, identity, undrawn and off-balance.')
        print('Simulation only: 4 bank customers, 3 in credit scope, batch coverage partial.')
        print('CNY known drawn=25000000, undrawn=18250000, off_balance=8750000 (separate categories).')


if __name__ == '__main__':
    main()
