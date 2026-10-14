#!/usr/bin/env python3
"""Switch existing business MCP registrations through platform APIs, preserving IDs and bindings."""

import argparse
import json
import re
from datetime import datetime, timezone
from pathlib import Path
from urllib.error import HTTPError, URLError
from urllib.parse import urlsplit
from urllib.request import Request, urlopen


DOMAINS = ("customer-relations", "business-fund-relations", "risk-exposures")
FIELDS = (
    "name", "display_name", "description", "transport", "command", "args_json", "url", "cwd",
    "env_refs_json", "header_env_refs_json", "tool_allowlist_json", "execution_timeout", "status",
)


def api(base, method, path, body=None):
    payload = None if body is None else json.dumps(body).encode("utf-8")
    request = Request(base.rstrip("/") + "/api/v1" + path, data=payload, method=method,
                      headers={"Content-Type": "application/json"})
    try:
        with urlopen(request, timeout=60) as response:
            return json.load(response)
    except HTTPError as error:
        # Do not echo response bodies, request headers, or environment values.
        raise RuntimeError(f"{method} {path}: HTTP {error.code}") from None
    except URLError:
        raise RuntimeError(f"{method} {path}: platform unavailable") from None


def domain_of(row):
    modes = [domain for domain in DOMAINS
             if f"--platform.mcp-server={domain}" in row.get("args_json", [])]
    if len(modes) == 1:
        return modes[0]
    for domain in DOMAINS:
        if row["name"] in (domain, domain.replace("-", "_")):
            return domain
    return None


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--platform-url", default="http://127.0.0.1:8000")
    parser.add_argument("--mcp-url", default="http://127.0.0.1:8001")
    parser.add_argument("--authorization-env", help="Platform environment variable holding the full Bearer header")
    parser.add_argument("--apply", action="store_true", help="Apply configuration changes; default is preview")
    parser.add_argument("--restore", type=Path, help="Restore registrations from a previous backup")
    args = parser.parse_args()
    for value in (args.platform_url, args.mcp_url):
        parsed = urlsplit(value)
        if (parsed.scheme not in ("http", "https") or not parsed.hostname or parsed.username
                or parsed.password or parsed.query or parsed.fragment):
            parser.error("URLs must be HTTP(S) service addresses without credentials, queries, or fragments")
    if args.authorization_env and not re.fullmatch(r"[A-Za-z_][A-Za-z0-9_]*", args.authorization_env):
        parser.error("--authorization-env must be an environment variable name")

    current = api(args.platform_url, "GET", "/mcp-servers")
    by_id = {row["id"]: row for row in current}
    if args.restore:
        targets = json.loads(args.restore.read_text(encoding="utf-8"))
        if not isinstance(targets, list) or not targets:
            parser.error("Backup must contain a nonempty registration array")
        if len({row["id"] for row in targets}) != len(targets):
            parser.error("Backup contains duplicate IDs")
        if any(row["id"] not in by_id for row in targets):
            parser.error("A backed-up registration no longer exists; restore aborted")
    else:
        targets = []
        for domain in DOMAINS:
            matches = [row for row in current if domain_of(row) == domain]
            if len(matches) != 1:
                parser.error(f"Expected exactly one existing registration for {domain}; found {len(matches)}")
            target = dict(matches[0])
            target.update(transport="http", command=None, args_json=[], cwd=None, env_refs_json={},
                          url=args.mcp_url.rstrip("/") + "/mcp/" + domain,
                          header_env_refs_json=({"Authorization": args.authorization_env}
                                                if args.authorization_env else {}))
            targets.append(target)

    for row in targets:
        print(f"{row['id']} {row['name']}: {row['transport']}")
    if not args.apply:
        print("Preview only. Add --apply to update these registrations; task snapshots remain unchanged.")
        return

    backup_dir = Path(__file__).resolve().parents[1] / "data" / "mcp-config-backups"
    backup_dir.mkdir(parents=True, exist_ok=True)
    backup = backup_dir / (datetime.now(timezone.utc).strftime("%Y%m%dT%H%M%S%fZ") + ".json")
    backup.write_text(json.dumps([by_id[row["id"]] for row in targets], ensure_ascii=False, indent=2) + "\n",
                      encoding="utf-8")
    backup.chmod(0o600)
    print(f"Backup: {backup}")
    updated = []
    try:
        for row in targets:
            api(args.platform_url, "PUT", "/mcp-servers/" + row["id"],
                {field: row.get(field) for field in FIELDS})
            updated.append(row["name"])
        after = {row["id"]: row for row in api(args.platform_url, "GET", "/mcp-servers")}
        for row in targets:
            if any(after[row["id"]].get(field) != row.get(field) for field in FIELDS):
                raise RuntimeError("Registration verification failed")
        for row in targets:
            result = api(args.platform_url, "POST", "/mcp-servers/" + row["id"] + "/test", {})
            if result["status"] != "ok":
                raise RuntimeError(f"Connection test failed: {row['name']}")
            print(f"Verified {row['name']}: {len(result['tools'])} tools")
    except RuntimeError:
        print("Updated registrations: " + ", ".join(updated))
        print(f"Changes may be partial. Restore using --restore {backup} --apply after checking service state.")
        raise


if __name__ == "__main__":
    try:
        main()
    except (RuntimeError, ValueError, OSError) as error:
        raise SystemExit(str(error)) from None
