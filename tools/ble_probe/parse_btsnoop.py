#!/usr/bin/env python3
"""Pure-stdlib parser for Android btsnoop_hci.log BLE ATT/GATT traffic.

Extracts HCI connection metadata and ATT PDUs (Exchange MTU, Read, Write Request,
Write Command, Handle Value Notification/Indication, Discovery responses) from a
btsnoop capture recorded with Android's official Pebble Qore companion app.
"""

from __future__ import annotations

import argparse
import datetime as dt
import json
import struct
import sys
from pathlib import Path
from typing import Any

BTSNOOP_MAGIC = b"btsnoop\x00"
BTSNOOP_HEADER_LEN = 16
BTSNOOP_EPOCH_DELTA_US = 0x00DCDDB30F2F8000  # microseconds from 0000-01-01 to 1970-01-01

# HCI H4 packet types (datalink 1002)
HCI_CMD = 0x01
HCI_ACL = 0x02
HCI_EVT = 0x04

# L2CAP fixed channel for BLE ATT
L2CAP_CID_ATT = 0x0004
L2CAP_CID_SMP = 0x0006

ATT_OPCODES: dict[int, str] = {
    0x01: "ERROR_RSP",
    0x02: "EXCHANGE_MTU_REQ",
    0x03: "EXCHANGE_MTU_RSP",
    0x04: "FIND_INFORMATION_REQ",
    0x05: "FIND_INFORMATION_RSP",
    0x06: "FIND_BY_TYPE_VALUE_REQ",
    0x07: "FIND_BY_TYPE_VALUE_RSP",
    0x08: "READ_BY_TYPE_REQ",
    0x09: "READ_BY_TYPE_RSP",
    0x0A: "READ_REQ",
    0x0B: "READ_RSP",
    0x0C: "READ_BLOB_REQ",
    0x0D: "READ_BLOB_RSP",
    0x10: "READ_BY_GROUP_TYPE_REQ",
    0x11: "READ_BY_GROUP_TYPE_RSP",
    0x12: "WRITE_REQ",
    0x13: "WRITE_RSP",
    0x1B: "HANDLE_VALUE_NTF",
    0x1D: "HANDLE_VALUE_IND",
    0x1E: "HANDLE_VALUE_CFM",
    0x52: "WRITE_CMD",
    0xD2: "SIGNED_WRITE_CMD",
}

SMP_OPCODES: dict[int, str] = {
    0x01: "PAIRING_REQ",
    0x02: "PAIRING_RSP",
    0x03: "PAIRING_CONFIRM",
    0x04: "PAIRING_RANDOM",
    0x05: "PAIRING_FAILED",
    0x06: "ENCRYPTION_INFO",
    0x07: "MASTER_IDENTIFICATION",
    0x08: "IDENTITY_INFO",
    0x09: "IDENTITY_ADDR_INFO",
    0x0A: "SIGNING_INFO",
    0x0B: "SECURITY_REQ",
    0x0C: "PAIRING_PUBLIC_KEY",
    0x0D: "PAIRING_DHKEY_CHECK",
}


def format_bt_addr(addr_le: bytes) -> str:
    return ":".join(f"{b:02X}" for b in reversed(addr_le))


def btsnoop_ts_to_iso(ts_us: int) -> str:
    unix_us = ts_us - BTSNOOP_EPOCH_DELTA_US
    seconds, micros = divmod(unix_us, 1_000_000)
    try:
        return (
            dt.datetime.fromtimestamp(seconds, tz=dt.timezone.utc)
            .replace(microsecond=micros)
            .isoformat()
        )
    except (OverflowError, OSError, ValueError):
        return f"raw:{ts_us}"


def parse_att_pdu(pdu: bytes) -> dict[str, Any]:
    if not pdu:
        return {"opcode": None, "opcode_name": "EMPTY", "raw_hex": ""}
    opcode = pdu[0]
    info: dict[str, Any] = {
        "opcode": f"0x{opcode:02x}",
        "opcode_name": ATT_OPCODES.get(opcode, f"ATT_0x{opcode:02X}"),
        "raw_hex": pdu.hex(),
    }
    if opcode in (0x0A, 0x0C) and len(pdu) >= 3:
        info["handle"] = f"0x{struct.unpack_from('<H', pdu, 1)[0]:04x}"
    elif opcode in (0x12, 0x52, 0x1B, 0x1D) and len(pdu) >= 3:
        info["handle"] = f"0x{struct.unpack_from('<H', pdu, 1)[0]:04x}"
        info["value_hex"] = pdu[3:].hex()
    elif opcode in (0x02, 0x03) and len(pdu) >= 3:
        info["mtu"] = struct.unpack_from("<H", pdu, 1)[0]
    elif opcode == 0x01 and len(pdu) >= 5:
        info["req_opcode"] = f"0x{pdu[1]:02x}"
        info["handle"] = f"0x{struct.unpack_from('<H', pdu, 2)[0]:04x}"
        info["error_code"] = f"0x{pdu[4]:02x}"
    return info


def parse_btsnoop_bytes(data: bytes, filter_addr: str | None = None) -> dict[str, Any]:
    if len(data) < BTSNOOP_HEADER_LEN or data[:8] != BTSNOOP_MAGIC:
        raise ValueError("Not a valid btsnoop file (missing 'btsnoop\\0' header).")

    version, datalink = struct.unpack_from(">II", data, 8)
    if version != 1:
        raise ValueError(f"Unsupported btsnoop version: {version}")
    if datalink != 1002:
        raise ValueError(
            f"Unsupported btsnoop datalink type {datalink} (expected 1002 HCI UART H4)."
        )

    norm_filter = filter_addr.upper() if filter_addr else None
    conn_addrs: dict[int, str] = {}
    reassembly: dict[tuple[int, str], bytearray] = {}
    expected_len: dict[tuple[int, str], int] = {}
    events: list[dict[str, Any]] = []
    smp_events: list[dict[str, Any]] = []
    connections: list[dict[str, Any]] = []

    offset = BTSNOOP_HEADER_LEN
    record_idx = 0

    while offset + 24 <= len(data):
        orig_len, incl_len, flags, _drops, ts_us = struct.unpack_from(">IIIIQ", data, offset)
        offset += 24
        if offset + incl_len > len(data):
            break
        pkt = data[offset : offset + incl_len]
        offset += incl_len
        record_idx += 1
        if not pkt or incl_len < orig_len:
            continue

        direction = "RX" if (flags & 0x01) else "TX"
        h4_type = pkt[0]
        body = pkt[1:]

        if h4_type == HCI_EVT and len(body) >= 2:
            evt_code, _param_len = body[0], body[1]
            params = body[2:]
            # LE Meta Event (0x3E)
            if evt_code == 0x3E and params:
                sub = params[0]
                # LE Connection Complete (0x01)
                if sub == 0x01 and len(params) >= 19 and params[1] == 0x00:
                    handle = struct.unpack_from("<H", params, 2)[0] & 0x0FFF
                    peer = format_bt_addr(params[6:12])
                    conn_addrs[handle] = peer
                    connections.append(
                        {
                            "timestamp_utc": btsnoop_ts_to_iso(ts_us),
                            "event": "LE_CONNECTION_COMPLETE",
                            "conn_handle": f"0x{handle:04x}",
                            "peer_addr": peer,
                            "addr_type": params[5],
                        }
                    )
                # LE Enhanced Connection Complete (0x0A)
                elif sub == 0x0A and len(params) >= 31 and params[1] == 0x00:
                    handle = struct.unpack_from("<H", params, 2)[0] & 0x0FFF
                    peer = format_bt_addr(params[6:12])
                    conn_addrs[handle] = peer
                    connections.append(
                        {
                            "timestamp_utc": btsnoop_ts_to_iso(ts_us),
                            "event": "LE_ENHANCED_CONNECTION_COMPLETE",
                            "conn_handle": f"0x{handle:04x}",
                            "peer_addr": peer,
                            "addr_type": params[5],
                        }
                    )
            continue

        if h4_type != HCI_ACL or len(body) < 4:
            continue

        handle_flags, acl_len = struct.unpack_from("<HH", body, 0)
        handle = handle_flags & 0x0FFF
        pb_flag = (handle_flags >> 12) & 0x03
        acl_payload = body[4 : 4 + acl_len]
        key = (handle, direction)

        # PB=0b00 or 0b10 starts a new L2CAP PDU; PB=0b01 is continuation
        if pb_flag in (0x00, 0x02):
            if len(acl_payload) < 4:
                continue
            l2cap_len, cid = struct.unpack_from("<HH", acl_payload, 0)
            total_needed = 4 + l2cap_len
            buf = bytearray(acl_payload)
            if len(buf) < total_needed:
                reassembly[key] = buf
                expected_len[key] = total_needed
                continue
            full_l2cap = bytes(buf[:total_needed])
        elif pb_flag == 0x01 and key in reassembly:
            reassembly[key].extend(acl_payload)
            if len(reassembly[key]) < expected_len[key]:
                continue
            full_l2cap = bytes(reassembly.pop(key)[: expected_len.pop(key)])
        else:
            continue

        _l2cap_len, cid = struct.unpack_from("<HH", full_l2cap, 0)
        sdu = full_l2cap[4:]
        peer = conn_addrs.get(handle)
        if norm_filter and (peer is None or peer.upper() != norm_filter):
            continue

        if cid == L2CAP_CID_ATT:
            entry = {
                "record": record_idx,
                "timestamp_utc": btsnoop_ts_to_iso(ts_us),
                "direction": direction,
                "conn_handle": f"0x{handle:04x}",
                "peer_addr": peer,
                **parse_att_pdu(sdu),
            }
            events.append(entry)
        elif cid == L2CAP_CID_SMP and sdu:
            smp_code = sdu[0]
            smp_events.append(
                {
                    "record": record_idx,
                    "timestamp_utc": btsnoop_ts_to_iso(ts_us),
                    "direction": direction,
                    "conn_handle": f"0x{handle:04x}",
                    "peer_addr": peer,
                    "opcode": f"0x{smp_code:02x}",
                    "opcode_name": SMP_OPCODES.get(smp_code, f"SMP_0x{smp_code:02X}"),
                    "raw_hex": sdu.hex(),
                }
            )

    return {
        "connections": connections,
        "smp_events": smp_events,
        "att_events": events,
    }


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        description="Extract BLE ATT/GATT and SMP events from Android btsnoop_hci.log."
    )
    parser.add_argument("input", type=Path, help="Path to btsnoop_hci.log")
    parser.add_argument("--addr", type=str, default=None, help="Filter by peer BLE MAC address.")
    parser.add_argument("--json-out", type=Path, default=None, help="Write extracted JSON report.")
    parser.add_argument(
        "--only-data",
        action="store_true",
        help="Print only WRITE_REQ, WRITE_CMD, HANDLE_VALUE_NTF, HANDLE_VALUE_IND, and READ_RSP.",
    )
    args = parser.parse_args(argv)

    if not args.input.is_file():
        print(f"Error: File not found: {args.input}", file=sys.stderr)
        return 2

    result = parse_btsnoop_bytes(args.input.read_bytes(), filter_addr=args.addr)

    if result["connections"]:
        print("== LE Connections ==")
        for conn in result["connections"]:
            print(f"  {conn['timestamp_utc']}  {conn['conn_handle']}  {conn['peer_addr']}  {conn['event']}")

    if result["smp_events"]:
        print("\n== SMP (Pairing / Bonding) Events ==")
        for ev in result["smp_events"]:
            print(
                f"  #{ev['record']} {ev['direction']} {ev['conn_handle']} "
                f"{ev['opcode_name']}  {ev['raw_hex']}"
            )

    interesting = {"WRITE_REQ", "WRITE_CMD", "HANDLE_VALUE_NTF", "HANDLE_VALUE_IND", "READ_RSP"}
    shown = 0
    print("\n== ATT Events ==")
    for ev in result["att_events"]:
        if args.only_data and ev["opcode_name"] not in interesting:
            continue
        shown += 1
        handle = ev.get("handle", "")
        payload = ev.get("value_hex", ev.get("raw_hex", ""))
        peer = f" [{ev['peer_addr']}]" if ev.get("peer_addr") else ""
        print(
            f"  #{ev['record']:>5} {ev['timestamp_utc']} {ev['direction']} "
            f"{ev['conn_handle']}{peer} {ev['opcode_name']:<22} {handle:<7} {payload}"
        )

    print(
        f"\nSummary: {len(result['connections'])} connection(s), "
        f"{len(result['smp_events'])} SMP event(s), "
        f"{len(result['att_events'])} ATT event(s) ({shown} shown)."
    )

    if args.json_out:
        args.json_out.parent.mkdir(parents=True, exist_ok=True)
        args.json_out.write_text(json.dumps(result, indent=2), encoding="utf-8")
        print(f"JSON written to: {args.json_out}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
