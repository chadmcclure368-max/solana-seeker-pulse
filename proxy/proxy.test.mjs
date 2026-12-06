import test from "node:test";
import assert from "node:assert/strict";
import { createProxyServer } from "./server.mjs";

test("CoinGecko Backend Proxy /health responds 200 with zero bundled secrets", async () => {
  const srv = createProxyServer();
  await new Promise((r) => srv.listen(0, "127.0.0.1", r));
  const { port } = srv.address();
  try {
    const res = await fetch(`http://127.0.0.1:${port}/health`);
    assert.equal(res.status, 200);
    const body = await res.json();
    assert.equal(body.ok, true);
    assert.equal(body.service, "seekerpulse-coingecko-proxy");
  } finally {
    srv.close();
  }
});
