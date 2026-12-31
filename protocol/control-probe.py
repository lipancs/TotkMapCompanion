#!/usr/bin/env python3
"""Small read-only Control Socket probe for TOTK PC Recomp.

Examples:
    python3 protocol/control-probe.py --host 127.0.0.1 --port 7777 pos
    python3 protocol/control-probe.py --host 192.168.1.50 --port 7777 --watch

Requires only the Python standard library. It never sends anything that writes game state.
"""

from __future__ import annotations

import argparse
import json
import socket
import sys
import time


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Probe Recomp's read-only Control Socket")
    parser.add_argument("--host", default="127.0.0.1")
    parser.add_argument("--port", type=int, default=7777)
    parser.add_argument("--timeout", type=float, default=10.0, help="connect and read timeout")
    parser.add_argument(
        "command",
        nargs="?",
        default="help",
        help="help, pos, state, or --watch",
    )
    parser.add_argument("--watch", action="store_true", help="poll pos and state until Ctrl+C")
    parser.add_argument("--interval", type=float, default=0.5, help="watch poll interval in seconds")
    return parser.parse_args()


def request(reader, writer, command: str) -> dict:
    writer.write(command + "\n")
    writer.flush()
    line = reader.readline()
    if not line:
        raise ConnectionError("server closed the connection")
    try:
        return json.loads(line)
    except json.JSONDecodeError as error:
        raise ValueError(f"not a JSON line: {line[:200]!r}") from error


def print_reply(label: str, reply: dict) -> None:
    stamp = time.strftime("%H:%M:%S")
    print(f"[{stamp}] {label}: {json.dumps(reply, ensure_ascii=False)}", flush=True)


def main() -> int:
    args = parse_args()
    if args.command not in {"help", "pos", "state"} and not args.watch:
        print("command must be help, pos, state, or use --watch", file=sys.stderr)
        return 2

    try:
        with socket.create_connection((args.host, args.port), timeout=args.timeout) as sock:
            sock.settimeout(args.timeout)
            reader = sock.makefile("r", encoding="utf-8", newline="\n")
            writer = sock.makefile("w", encoding="utf-8", newline="\n")
            try:
                if args.watch:
                    last_state = 0.0
                    while True:
                        now = time.monotonic()
                        if now - last_state >= 5.0:
                            print_reply("state", request(reader, writer, "state"))
                            last_state = now
                        print_reply("pos", request(reader, writer, "pos"))
                        time.sleep(max(0.1, args.interval))
                else:
                    print_reply(args.command, request(reader, writer, args.command))
            finally:
                reader.close()
                writer.close()
    except KeyboardInterrupt:
        print("\nstopped", file=sys.stderr)
        return 130
    except (OSError, ValueError, ConnectionError) as error:
        print(f"error: {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
