import test from "node:test";
import assert from "node:assert/strict";
import { encodeQrMatrix } from "./qr.mjs";

function assertFinderPattern(modules, top, left) {
  for (let dr = 0; dr < 7; dr++) {
    for (let dc = 0; dc < 7; dc++) {
      const expected = (dr === 0 || dr === 6 || dc === 0 || dc === 6 || (dr >= 2 && dr <= 4 && dc >= 2 && dc <= 4)) ? 1 : 0;
      assert.equal(modules[top + dr][left + dc], expected, `Finder mismatch at (${top + dr},${left + dc})`);
    }
  }
}

test("encodeQrMatrix builds valid ISO/IEC 18004 finder, timing, and dark module geometry for BTC & USDC URIs", () => {
  const btcUri = "bitcoin:bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh?amount=0.04663043&label=LG+Digital+Hardware&message=Order+LGD-261129-1234";
  const qr = encodeQrMatrix(btcUri);
  assert.ok(qr.version >= 5 && qr.version <= 10);
  assert.equal(qr.size, 17 + qr.version * 4);
  assert.equal(qr.modules.length, qr.size);

  assertFinderPattern(qr.modules, 0, 0);
  assertFinderPattern(qr.modules, 0, qr.size - 7);
  assertFinderPattern(qr.modules, qr.size - 7, 0);
  // Fixed dark module at (4*V + 9, 8) = (size - 8, 8)
  assert.equal(qr.modules[qr.size - 8][8], 1);
  // Timing patterns alternate on row 6 and col 6
  for (let i = 8; i < qr.size - 8; i++) {
    assert.equal(qr.modules[6][i], i % 2 === 0 ? 1 : 0);
    assert.equal(qr.modules[i][6], i % 2 === 0 ? 1 : 0);
  }

  const usdcUri = "ethereum:0xA0b86991c6218b36c1d19D4a2e9Eb0cE3606eB48/transfer?address=0x71C7656EC7ab88b098defB751B7401B5f6d8976F&uint256=4290000000";
  const usdcQr = encodeQrMatrix(usdcUri);
  assertFinderPattern(usdcQr.modules, 0, 0);
  assertFinderPattern(usdcQr.modules, 0, usdcQr.size - 7);
  assertFinderPattern(usdcQr.modules, usdcQr.size - 7, 0);
});

test("encodeQrMatrix rejects payloads beyond Version 10 capacity", () => {
  assert.throws(() => encodeQrMatrix("x".repeat(300)), /exceeds maximum/);
});
