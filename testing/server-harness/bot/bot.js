// Headless offline-mode client for the NovaRelics real-server harness.
// It only does what the server-side harness plugin asks for over chat:
//   NRH:anvil:x:y:z  -> open the anvil, put sword + relic in, take the result, close
//   NRH:quit         -> disconnect
// Usage: node bot.js <port> <minecraft-version>
'use strict';
const mineflayer = require('mineflayer');

const [port, serverVersion] = process.argv.slice(2);
const log = (...a) => console.log('[bot]', ...a);

// Use the mineflayer-tested release that speaks the same protocol as the server
// (e.g. 1.21.7 -> 1.21.8, both protocol 772); otherwise minecraft-protocol guesses "1.21".
function clientVersion(v) {
  const md = require('minecraft-data');
  const tested = require('mineflayer/lib/version').testedVersions;
  const want = md.versionsByMinecraftVersion.pc[v];
  if (!want || tested.includes(v)) return v;
  const same = tested.filter((t) => md.versionsByMinecraftVersion.pc[t]
      && md.versionsByMinecraftVersion.pc[t].version === want.version);
  return same.length ? same[same.length - 1] : v;
}
const version = clientVersion(serverVersion);
log('server', serverVersion, 'client protocol version', version);
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

const bot = mineflayer.createBot({
  host: '127.0.0.1',
  port: Number(port),
  username: 'NRBot',
  auth: 'offline',
  version,
  respawn: true,
  hideErrors: false,
});

bot.once('spawn', () => log('spawned'));
bot.on('death', () => log('died'));
bot.on('kicked', (reason) => { log('kicked', JSON.stringify(reason)); process.exit(2); });
bot.on('error', (err) => log('error', err && err.message));
bot.on('end', (reason) => { log('end', reason); process.exit(0); });

let busy = false;
bot.on('messagestr', async (msg) => {
  if (!msg.startsWith('NRH:') || busy) return;
  const parts = msg.trim().split(':');
  if (parts[1] === 'quit') { log('quit requested'); bot.quit(); return; }
  if (parts[1] === 'anvil') {
    busy = true;
    try { await useAnvil(Number(parts[2]), Number(parts[3]), Number(parts[4])); } catch (e) { log('anvil error', e && e.stack); }
    busy = false;
  }
});

function findSlot(window, name) {
  for (let i = window.inventoryStart; i < window.inventoryEnd; i++) {
    const it = window.slots[i];
    if (it && it.name === name) return i;
  }
  return -1;
}

async function move(window, from, to) {
  await bot.clickWindow(from, 0, 0);   // pick up
  await sleep(150);
  await bot.clickWindow(to, 0, 0);     // put down
  await sleep(250);
}

async function useAnvil(x, y, z) {
  const { Vec3 } = require('vec3');
  await sleep(1000);   // let the teleport and inventory updates arrive
  const block = bot.blockAt(new Vec3(x, y, z));
  if (!block) { log('no block at', x, y, z); return; }
  // mineflayer's 1.20.5/1.20.6 item-component decoder sometimes drops a packet (PartialReadError),
  // occasionally the window-open one, so the attempt is repeated a few times.
  let window = null;
  for (let attempt = 1; attempt <= 4 && !window; attempt++) {
    log('opening', block.name, 'at', x, y, z, 'attempt', attempt);
    const opened = new Promise((resolve) => bot.once('windowOpen', resolve));
    await bot.lookAt(block.position.offset(0.5, 0.5, 0.5), true);
    bot.activateBlock(block);
    window = await Promise.race([opened, sleep(5000).then(() => null)]);
    if (!window && bot.currentWindow) bot.closeWindow(bot.currentWindow);
  }
  if (!window) { log('anvil did not open'); return; }
  log('window', window.type, 'slots', window.slots.length);

  const sword = findSlot(window, 'diamond_sword');
  const wool = findSlot(window, 'white_wool');
  log('sword slot', sword, 'wool slot', wool);
  if (sword < 0 || wool < 0) { bot.closeWindow(window); return; }
  await move(window, sword, 0);
  await move(window, wool, 1);
  await sleep(1000);   // wait for the server's result slot
  const result = window.slots[2];
  log('result slot', result ? `${result.name} x${result.count}` : 'empty');
  await bot.clickWindow(2, 0, 0);       // take the result onto the cursor
  await sleep(300);
  const free = window.firstEmptyInventorySlot ? window.firstEmptyInventorySlot() : -1;
  if (free !== null && free >= 0) await bot.clickWindow(free, 0, 0);
  await sleep(300);
  bot.closeWindow(window);
  log('anvil closed');
}

setTimeout(() => { log('hard timeout'); process.exit(3); }, 5 * 60 * 1000);
