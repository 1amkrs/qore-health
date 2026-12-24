"""Unit tests for parse_btsnoop.py using synthetic test-only btsnoop frames."""

from __future__ import annotations

import struct
import unittest

from parse_btsnoop import (
    BTSNOOP_EPOCH_DELTA_US,
    BTSNOOP_MAGIC,
    parse_btsnoop_bytes,
)


def _btsnoop_record(pkt: bytes, direction_rx: bool, ts_unix_s: int = 1700000000) -> bytes:
    flags = 0x01 if direction_rx else 0x00
    ts_us = BTSNOOP_EPOCH_DELTA_US + ts_unix_s * 1_000_000
    return struct.pack(">IIIIQ", len(pkt), len(pkt), flags, 0, ts_us) + pkt


def _acl_frame(handle: int, pb_flag: int, payload: bytes) -> bytes:
    handle_flags = (handle & 0x0FFF) | ((pb_flag & 0x03) << 12)
    return b"\x02" + struct.pack("<HH", handle_flags, len(payload)) + payload


def _l2cap_pdu(cid: int, sdu: bytes) -> bytes:
    return struct.pack("<HH", len(sdu), cid) + sdu


def _le_conn_complete(handle: int, peer_mac: str) -> bytes:
    mac_le = bytes(int(p, 16) for p in reversed(peer_mac.split(":")))
    params = (
        bytes([0x01, 0x00])  # subevent LE Connection Complete, status success
        + struct.pack("<H", handle)
        + bytes([0x00, 0x01])  # role central, peer random addr
        + mac_le
        + struct.pack("<HHH", 0x0018, 0x0000, 0x01F4)  # interval, latency, timeout
        + bytes([0x00])  # clock accuracy
    )
    return b"\x3e" + bytes([len(params)]) + params


class ParseBtsnoopTests(unittest.TestCase):
    def _build_capture(self, records: list[bytes]) -> bytes:
        header = BTSNOOP_MAGIC + struct.pack(">II", 1, 1002)
        return header + b"".join(records)

    def test_extracts_connection_smp_and_att_packets(self) -> None:
        conn_evt = b"\x04" + _le_conn_complete(0x0040, "11:22:33:44:55:66")
        write_cmd = _acl_frame(0x0040, 0x02, _l2cap_pdu(0x0004, bytes.fromhex("520010aabbcc")))
        ntf = _acl_frame(0x0040, 0x02, _l2cap_pdu(0x0004, bytes.fromhex("1b0012deadbeef")))
        smp_req = _acl_frame(0x0040, 0x02, _l2cap_pdu(0x0006, bytes.fromhex("0104000d100707")))

        raw = self._build_capture(
            [
                _btsnoop_record(conn_evt, direction_rx=True, ts_unix_s=1700000001),
                _btsnoop_record(smp_req, direction_rx=False, ts_unix_s=1700000002),
                _btsnoop_record(write_cmd, direction_rx=False, ts_unix_s=1700000003),
                _btsnoop_record(ntf, direction_rx=True, ts_unix_s=1700000004),
            ]
        )

        parsed = parse_btsnoop_bytes(raw)
        self.assertEqual(len(parsed["connections"]), 1)
        self.assertEqual(parsed["connections"][0]["peer_addr"], "11:22:33:44:55:66")

        self.assertEqual(len(parsed["smp_events"]), 1)
        self.assertEqual(parsed["smp_events"][0]["opcode_name"], "PAIRING_REQ")

        self.assertEqual(len(parsed["att_events"]), 2)
        self.assertEqual(parsed["att_events"][0]["opcode_name"], "WRITE_CMD")
        self.assertEqual(parsed["att_events"][0]["handle"], "0x1000")
        self.assertEqual(parsed["att_events"][0]["value_hex"], "aabbcc")
        self.assertEqual(parsed["att_events"][1]["opcode_name"], "HANDLE_VALUE_NTF")
        self.assertEqual(parsed["att_events"][1]["handle"], "0x1200")
        self.assertEqual(parsed["att_events"][1]["value_hex"], "deadbeef")

    def test_reassembles_fragmented_acl_notification(self) -> None:
        conn_evt = b"\x04" + _le_conn_complete(0x0041, "AA:BB:CC:DD:EE:FF")
        full_l2cap = _l2cap_pdu(0x0004, bytes.fromhex("1b21000102030405060708"))
        frag1 = _acl_frame(0x0041, 0x02, full_l2cap[:8])
        frag2 = _acl_frame(0x0041, 0x01, full_l2cap[8:])

        raw = self._build_capture(
            [
                _btsnoop_record(conn_evt, direction_rx=True),
                _btsnoop_record(frag1, direction_rx=True),
                _btsnoop_record(frag2, direction_rx=True),
            ]
        )

        parsed = parse_btsnoop_bytes(raw, filter_addr="aa:bb:cc:dd:ee:ff")
        self.assertEqual(len(parsed["att_events"]), 1)
        ev = parsed["att_events"][0]
        self.assertEqual(ev["opcode_name"], "HANDLE_VALUE_NTF")
        self.assertEqual(ev["handle"], "0x0021")
        self.assertEqual(ev["value_hex"], "0102030405060708")

    def test_rejects_invalid_header(self) -> None:
        with self.assertRaises(ValueError):
            parse_btsnoop_bytes(b"not-a-btsnoop-file")


if __name__ == "__main__":
    unittest.main()
