#!/usr/bin/env python3
"""Automated unit & property tests mirroring NEXUS Mobile AnalogMathEngine, Haptics, Profiles & Protocol rules."""
import json
import math
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

def apply_curve(mag: float, curve: str) -> float:
    m = max(0.0, min(1.0, mag))
    if curve == "LINEAR":
        return m
    if curve == "EXPONENTIAL":
        return m ** 2.2
    if curve == "AGGRESSIVE":
        return m ** 0.65
    if curve == "PRECISION":
        return 0.35 * m + 0.65 * (m ** 3.0)
    if curve == "FPS_S_CURVE":
        t = m * m * (3.0 - 2.0 * m)
        return max(0.0, min(1.0, 0.25 * m + 0.75 * t))
    raise ValueError(curve)

def process_stick(raw_x, raw_y, prev_x=0.0, prev_y=0.0, touched=True,
                  sens=100.0, sens_x=100.0, sens_y=100.0, inner=0.08, outer=0.96,
                  curve="LINEAR", smoothing=0.0, spring=0.35, max_out=1.0, inv_x=False, inv_y=False):
    if not (math.isfinite(raw_x) and math.isfinite(raw_y)):
        return (0.0, 0.0)
    if not touched:
        decay = 1.0 - max(0.05, min(1.0, spring))
        nx, ny = prev_x * decay, prev_y * decay
        return (0.0, 0.0) if math.hypot(nx, ny) < 0.005 else (nx, ny)
    mag = math.hypot(raw_x, raw_y)
    if mag <= inner:
        return (0.0, 0.0)
    norm = max(0.0, min(1.0, (mag - inner) / (outer - inner)))
    curved = apply_curve(norm, curve)
    dx, dy = raw_x / mag, raw_y / mag
    g = max(1.0, min(200.0, sens)) / 100.0
    ox = dx * curved * (max(1.0, min(200.0, sens_x)) / 100.0) * g
    oy = dy * curved * (max(1.0, min(200.0, sens_y)) / 100.0) * g
    if inv_x: ox = -ox
    if inv_y: oy = -oy
    om = math.hypot(ox, oy)
    if om > max_out:
        ox, oy = (ox / om) * max_out, (oy / om) * max_out
    alpha = 1.0 - max(0.0, min(0.85, smoothing))
    return (max(-1.0, min(1.0, prev_x + (ox - prev_x) * alpha)),
            max(-1.0, min(1.0, prev_y + (oy - prev_y) * alpha)))

def process_trigger(raw, sens=100.0, inner=0.05, outer=0.98, curve="LINEAR", digital=False, thresh=0.35):
    if not math.isfinite(raw):
        return 0.0
    v = max(0.0, min(1.0, raw))
    if digital:
        return 1.0 if v >= thresh else 0.0
    if v <= inner:
        return 0.0
    norm = max(0.0, min(1.0, (v - inner) / (outer - inner)))
    return max(0.0, min(1.0, apply_curve(norm, curve) * (sens / 100.0)))

def is_private_lan_ip(ip: str) -> bool:
    parts = ip.split(".")
    if len(parts) != 4:
        return False
    try:
        nums = [int(p) for p in parts]
    except ValueError:
        return False
    if any(n < 0 or n > 255 for n in nums):
        return False
    return nums[0] == 10 or (nums[0] == 172 and 16 <= nums[1] <= 31) or (nums[0] == 192 and nums[1] == 168) or nums == [127, 0, 0, 1]

class TestNexusCore(unittest.TestCase):
    def test_protocol_schema_valid_json(self):
        schema = json.loads((ROOT / "protocol/nexus_protocol_v1.json").read_text())
        self.assertEqual(schema["properties"]["v"]["const"], 1)
        self.assertIn("input_state", schema["properties"]["type"]["enum"])

    def test_deadzone_prevents_drift(self):
        self.assertEqual(process_stick(0.05, -0.04, inner=0.08), (0.0, 0.0))
        self.assertEqual(process_stick(0.08, 0.0, inner=0.08), (0.0, 0.0))
        x, y = process_stick(0.5, 0.0, inner=0.08)
        self.assertGreater(x, 0.4)
        self.assertEqual(y, 0.0)

    def test_360_degree_unit_circle_clamping(self):
        for deg in range(0, 360, 15):
            rad = math.radians(deg)
            x, y = process_stick(math.cos(rad) * 1.4, math.sin(rad) * 1.4, sens=200.0, max_out=1.0)
            self.assertLessEqual(math.hypot(x, y), 1.0001)

    def test_all_five_response_curves_monotonic(self):
        for curve in ["LINEAR", "EXPONENTIAL", "AGGRESSIVE", "PRECISION", "FPS_S_CURVE"]:
            vals = [apply_curve(i / 100.0, curve) for i in range(101)]
            self.assertAlmostEqual(vals[0], 0.0, places=5)
            self.assertAlmostEqual(vals[-1], 1.0, places=5)
            for a, b in zip(vals, vals[1:]):
                self.assertLessEqual(a, b + 1e-6)

    def test_axis_inversion_and_independent_xy_sensitivity(self):
        x, y = process_stick(0.5, 0.5, sens_x=50.0, sens_y=150.0, inv_x=True, inv_y=False, inner=0.0, outer=1.0)
        self.assertLess(x, 0.0)
        self.assertGreater(y, 0.0)
        self.assertGreater(abs(y), abs(x))

    def test_spring_back_returns_exact_zero(self):
        x, y = 0.9, -0.8
        for _ in range(30):
            x, y = process_stick(0.0, 0.0, prev_x=x, prev_y=y, touched=False, spring=0.35)
        self.assertEqual((x, y), (0.0, 0.0))

    def test_triggers_analog_and_digital(self):
        self.assertEqual(process_trigger(0.03, inner=0.05), 0.0)
        self.assertAlmostEqual(process_trigger(1.0), 1.0)
        self.assertEqual(process_trigger(0.30, digital=True, thresh=0.35), 0.0)
        self.assertEqual(process_trigger(0.40, digital=True, thresh=0.35), 1.0)

    def test_simultaneous_button_bitmasks(self):
        chord = 0x1000 | 0x2000 | 0x0100 | 0x0200 | 0x0040  # A + B + LB + RB + L3
        self.assertEqual(chord, 0x3340)
        self.assertTrue(chord & 0x1000)
        self.assertTrue(chord & 0x0200)

    def test_lan_only_ip_validation(self):
        self.assertTrue(is_private_lan_ip("192.168.1.42"))
        self.assertTrue(is_private_lan_ip("10.0.0.5"))
        self.assertTrue(is_private_lan_ip("172.20.10.2"))
        self.assertTrue(is_private_lan_ip("127.0.0.1"))
        self.assertFalse(is_private_lan_ip("8.8.8.8"))
        self.assertFalse(is_private_lan_ip("172.32.0.1"))

if __name__ == "__main__":
    unittest.main(verbosity=2)
