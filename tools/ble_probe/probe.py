#!/usr/bin/env python3
"""Read-only BLE discovery, GATT enumeration, and notification recorder.

Designed for Milestone 1 protocol investigation of the Pebble Qore PFB94.
This tool intentionally performs NO unsolicited writes and sends NO guessed
protocol commands.
"""

from __future__ import annotations

import argparse
import asyncio
import datetime as dt
import json
import sys
from pathlib import Path
from typing import Any


def utc_now_iso() -> str:
    return dt.datetime.now(dt.timezone.utc).isoformat()


def _import_bleak() -> tuple[Any, Any]:
    try:
        from bleak import BleakClient, BleakScanner
    except ImportError as exc:
        print(
            "Error: 'bleak' is not installed.\n"
            "Install it with: pip install -r tools/ble_probe/requirements.txt",
            file=sys.stderr,
        )
        raise SystemExit(2) from exc
    return BleakClient, BleakScanner


def _serialize_adv(device: Any, adv: Any) -> dict[str, Any]:
    manufacturer_data = {
        f"0x{cid:04x}": payload.hex()
        for cid, payload in sorted(getattr(adv, "manufacturer_data", {}).items())
    }
    service_data = {
        uuid: payload.hex()
        for uuid, payload in sorted(getattr(adv, "service_data", {}).items())
    }
    return {
        "timestamp_utc": utc_now_iso(),
        "address": device.address,
        "name": device.name,
        "local_name": getattr(adv, "local_name", None),
        "rssi": getattr(adv, "rssi", None),
        "tx_power": getattr(adv, "tx_power", None),
        "service_uuids": list(getattr(adv, "service_uuids", []) or []),
        "manufacturer_data": manufacturer_data,
        "service_data": service_data,
    }


def _write_jsonl(path: Path | None, record: dict[str, Any]) -> None:
    if path is None:
        return
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("a", encoding="utf-8") as fh:
        fh.write(json.dumps(record) + "\n")


async def cmd_scan(args: argparse.Namespace) -> int:
    _, BleakScanner = _import_bleak()
    out_path = Path(args.out) if args.out else None
    needle = args.filter.lower() if args.filter else None
    seen: dict[str, dict[str, Any]] = {}

    if out_path and out_path.exists() and not args.append:
        out_path.unlink()

    def on_detect(device: Any, adv: Any) -> None:
        rec = _serialize_adv(device, adv)
        label = (rec["name"] or rec["local_name"] or "").lower()
        if needle and needle not in label and needle not in rec["address"].lower():
            return
        _write_jsonl(out_path, rec)
        is_new = rec["address"] not in seen
        seen[rec["address"]] = rec
        if is_new or args.verbose:
            display_name = rec["name"] or rec["local_name"] or "<unnamed>"
            print(
                f"[{rec['rssi']} dBm] {rec['address']}  {display_name}  "
                f"uuids={rec['service_uuids']}  mfg={rec['manufacturer_data']}"
            )

    print(f"Scanning for BLE advertisements for {args.timeout:.1f}s...")
    scanner = BleakScanner(detection_callback=on_detect)
    await scanner.start()
    await asyncio.sleep(args.timeout)
    await scanner.stop()

    print(f"Done. Unique devices matched: {len(seen)}")
    if out_path:
        print(f"Advertisement log written to: {out_path}")
    return 0


async def cmd_gatt(args: argparse.Namespace) -> int:
    BleakClient, _ = _import_bleak()
    print(f"Connecting to {args.addr} (timeout={args.timeout:.1f}s)...")
    async with BleakClient(args.addr, timeout=args.timeout) as client:
        mtu = getattr(client, "mtu_size", None)
        report: dict[str, Any] = {
            "timestamp_utc": utc_now_iso(),
            "address": client.address,
            "is_connected": client.is_connected,
            "mtu_size": mtu,
            "services": [],
        }
        print(f"Connected. MTU={mtu}")

        for svc in client.services:
            svc_entry: dict[str, Any] = {
                "uuid": svc.uuid,
                "handle": svc.handle,
                "description": svc.description,
                "characteristics": [],
            }
            print(f"\nSERVICE {svc.uuid} (handle=0x{svc.handle:04x}) - {svc.description}")

            for char in svc.characteristics:
                props = list(char.properties)
                char_entry: dict[str, Any] = {
                    "uuid": char.uuid,
                    "handle": char.handle,
                    "description": char.description,
                    "properties": props,
                    "read_hex": None,
                    "read_utf8": None,
                    "read_error": None,
                    "descriptors": [],
                }
                print(
                    f"  CHAR {char.uuid} (handle=0x{char.handle:04x}) "
                    f"props={props} - {char.description}"
                )

                if args.read and "read" in props:
                    try:
                        data = await client.read_gatt_char(char.uuid)
                        raw = bytes(data)
                        char_entry["read_hex"] = raw.hex()
                        try:
                            text = raw.decode("utf-8")
                            if all(32 <= ord(c) < 127 or c in "\r\n\t" for c in text):
                                char_entry["read_utf8"] = text
                        except UnicodeDecodeError:
                            pass
                        extra = f' ("{char_entry["read_utf8"]}")' if char_entry["read_utf8"] else ""
                        print(f"    READ: {raw.hex()}{extra}")
                    except Exception as exc:  # BLE errors vary across OS backends
                        char_entry["read_error"] = str(exc)
                        print(f"    READ ERROR: {exc}")

                for desc in char.descriptors:
                    desc_entry: dict[str, Any] = {
                        "uuid": desc.uuid,
                        "handle": desc.handle,
                        "description": desc.description,
                        "read_hex": None,
                        "read_error": None,
                    }
                    if args.read:
                        try:
                            dval = bytes(await client.read_gatt_descriptor(desc.handle))
                            desc_entry["read_hex"] = dval.hex()
                        except Exception as exc:
                            desc_entry["read_error"] = str(exc)
                    print(
                        f"    DESC {desc.uuid} (handle=0x{desc.handle:04x}) "
                        f"val={desc_entry['read_hex']} err={desc_entry['read_error']}"
                    )
                    char_entry["descriptors"].append(desc_entry)

                svc_entry["characteristics"].append(char_entry)
            report["services"].append(svc_entry)

    if args.out:
        out_path = Path(args.out)
        out_path.parent.mkdir(parents=True, exist_ok=True)
        out_path.write_text(json.dumps(report, indent=2), encoding="utf-8")
        print(f"\nGATT dump written to: {out_path}")
    return 0


async def cmd_listen(args: argparse.Namespace) -> int:
    BleakClient, _ = _import_bleak()
    out_path = Path(args.out) if args.out else None
    if out_path and out_path.exists() and not args.append:
        out_path.unlink()

    target_uuids = {u.lower() for u in (args.char or [])}
    received = 0

    def make_handler(char_uuid: str, char_handle: int):
        def _handler(_sender: Any, data: bytearray) -> None:
            nonlocal received
            received += 1
            raw = bytes(data)
            rec = {
                "timestamp_utc": utc_now_iso(),
                "event": "notify",
                "char_uuid": char_uuid,
                "char_handle": char_handle,
                "length": len(raw),
                "hex": raw.hex(),
            }
            _write_jsonl(out_path, rec)
            print(f"[{rec['timestamp_utc']}] {char_uuid} (len={len(raw)}): {raw.hex()}")

        return _handler

    print(f"Connecting to {args.addr} (timeout={args.timeout:.1f}s)...")
    async with BleakClient(args.addr, timeout=args.timeout) as client:
        subscribed: list[str] = []
        for svc in client.services:
            for char in svc.characteristics:
                if "notify" not in char.properties and "indicate" not in char.properties:
                    continue
                if target_uuids and char.uuid.lower() not in target_uuids:
                    continue
                try:
                    await client.start_notify(char.uuid, make_handler(char.uuid, char.handle))
                    subscribed.append(char.uuid)
                    print(f"Subscribed to {char.uuid} (props={list(char.properties)})")
                except Exception as exc:
                    print(f"Failed to subscribe to {char.uuid}: {exc}")

        if not subscribed:
            print("No matching notifiable/indicatable characteristics subscribed.")
            return 1

        print(f"Listening passively for {args.duration:.1f}s (no commands sent)...")
        await asyncio.sleep(args.duration)

        for uuid in subscribed:
            try:
                await client.stop_notify(uuid)
            except Exception:
                pass

    print(f"Done. Notifications received: {received}")
    if out_path:
        print(f"Notification log written to: {out_path}")
    return 0


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        description="Read-only BLE discovery & GATT diagnostic tool for Pebble Qore PFB94."
    )
    sub = parser.add_subparsers(dest="command", required=True)

    p_scan = sub.add_parser("scan", help="Passively scan BLE advertisements.")
    p_scan.add_argument("--timeout", type=float, default=10.0)
    p_scan.add_argument("--filter", type=str, default=None, help="Substring match on name or address.")
    p_scan.add_argument("--out", type=str, default=None, help="Output JSONL file path.")
    p_scan.add_argument("--append", action="store_true")
    p_scan.add_argument("--verbose", action="store_true", help="Print repeated advertisements.")
    p_scan.set_defaults(func=cmd_scan)

    p_gatt = sub.add_parser("gatt", help="Connect and enumerate GATT services/characteristics.")
    p_gatt.add_argument("--addr", type=str, required=True, help="BLE address/UUID.")
    p_gatt.add_argument("--timeout", type=float, default=20.0)
    p_gatt.add_argument("--read", action="store_true", help="Also read characteristics marked readable.")
    p_gatt.add_argument("--out", type=str, default=None, help="Output JSON file path.")
    p_gatt.set_defaults(func=cmd_gatt)

    p_listen = sub.add_parser("listen", help="Passively subscribe to notify/indicate characteristics.")
    p_listen.add_argument("--addr", type=str, required=True, help="BLE address/UUID.")
    p_listen.add_argument("--timeout", type=float, default=20.0)
    p_listen.add_argument("--duration", type=float, default=30.0)
    p_listen.add_argument("--char", action="append", help="Specific characteristic UUID to subscribe (repeatable).")
    p_listen.add_argument("--out", type=str, default=None, help="Output JSONL file path.")
    p_listen.add_argument("--append", action="store_true")
    p_listen.set_defaults(func=cmd_listen)

    return parser


def main(argv: list[str] | None = None) -> int:
    parser = build_parser()
    args = parser.parse_args(argv)
    return asyncio.run(args.func(args))


if __name__ == "__main__":
    raise SystemExit(main())
