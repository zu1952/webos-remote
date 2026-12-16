#!/usr/bin/env node
import dgram from 'node:dgram';
import fs from 'node:fs';
import http from 'node:http';
import path from 'node:path';
import readline from 'node:readline';
import { fileURLToPath } from 'node:url';
import { MinimalWebSocket } from './ws-client.mjs';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const KEYS_PATH = path.join(__dirname, '.webos-keys.json');
const REPORT_PATH = path.join(__dirname, 'report.json');

const WEBOS_MANIFEST = {
  manifestVersion: 1,
  appId: 'dev.zu1952.webosremote.probe',
  vendorId: 'dev.zu1952',
  localizedAppNames: { '': 'RemoteControl Probe' },
  localizedVendorNames: { '': 'RemoteControl' },
  permissions: [
    'LAUNCH',
    'LAUNCH_WEBAPP',
    'APP_TO_APP',
    'CLOSE',
    'TEST_OPEN',
    'TEST_PROTECTED',
    'CONTROL_AUDIO',
    'CONTROL_DISPLAY',
    'CONTROL_INPUT_JOYSTICK',
    'CONTROL_INPUT_MEDIA_RECORDING',
    'CONTROL_INPUT_MEDIA_PLAYBACK',
    'CONTROL_INPUT_TV',
    'CONTROL_INPUT_TEXT',
    'CONTROL_MOUSE_AND_KEYBOARD',
    'CONTROL_POWER',
    'READ_APP_STATUS',
    'READ_CURRENT_CHANNEL',
    'READ_INPUT_DEVICE_LIST',
    'READ_INSTALLED_APPS',
    'READ_LGE_TV_INPUT_EVENTS',
    'READ_NETWORK_STATE',
    'READ_RUNNING_APPS',
    'READ_TV_CHANNEL_LIST',
    'READ_TV_CURRENT_TIME',
    'WRITE_NOTIFICATION_TOAST',
  ],
  signatures: [
    {
      signatureVersion: 1,
      signature:
        'eyJhbGdvcml0aG0iOiJSU0EtU0hBMjU2Iiwia2V5SWQiOiJ0ZXN0LXNpZ25pbmctY2VydCIsInNpZ25hdHVyZVZlcnNpb24iOjF9',
    },
  ],
};

function printHelp() {
  console.log(`LG webOS Diagnostic Probe (zero-dependency Node.js CLI)

Usage:
  node probe.mjs [options]

Options:
  --discover          Discover LG webOS TVs on local Wi-Fi/LAN via SSDP and exit
  --ip <IP>           Connect directly to TV IP (skips discovery prompt if provided)
  --port <3000|3001>  Force port (default: tries ws:3000 then wss:3001)
  --tls               Force TLS (wss:// on port 3001 by default)
  -i, --interactive   Stay connected, print live TV events, and accept test commands
  -v, --verbose       Print low-level TCP/TLS/WebSocket handshake details
  --no-dump           Skip writing report.json
  -h, --help          Show this help message

Interactive commands:
  toast <message>          Show toast notification on TV
  vol <0-100>              Set TV volume
  mute <on|off>            Set TV mute
  launch <appId>           Launch app by ID
  input <inputId>          Switch external input (e.g. HDMI_1)
  services                 Print available SSAP service names
  settings <cat> [k1,k2]   Query system settings (picture/sound/option/network/time)
  store <appId>            Open app page in LG Content Store (com.webos.app.discovery)
  browser <url>            Open URL in TV web browser (com.webos.app.browser)
  key <NAME>               Send button via pointer socket (HOME, BACK, UP, DOWN, LEFT, RIGHT, ENTER, MENU)
  move <dx> <dy>           Move pointer cursor relative dx, dy
  click                    Click pointer
  scroll <dx> <dy>         Scroll pointer
  text <string>            Insert text into active TV input field
  enter                    Press Enter on remote keyboard
  quit                     Exit interactive mode
`);
}

function parseArgs(argv) {
  const args = {
    discover: false,
    ip: null,
    port: null,
    tls: false,
    interactive: false,
    verbose: false,
    noDump: false,
    help: false,
  };

  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    if (a === '--help' || a === '-h') args.help = true;
    else if (a === '--discover') args.discover = true;
    else if (a === '--tls') args.tls = true;
    else if (a === '--interactive' || a === '-i') args.interactive = true;
    else if (a === '--verbose' || a === '-v') args.verbose = true;
    else if (a === '--no-dump') args.noDump = true;
    else if (a === '--ip' && i + 1 < argv.length) args.ip = argv[++i];
    else if (a === '--port' && i + 1 < argv.length) args.port = Number(argv[++i]);
    else {
      console.error(`Unknown argument: ${a}`);
      process.exit(1);
    }
  }
  return args;
}

function loadSavedKeys() {
  try {
    if (fs.existsSync(KEYS_PATH)) {
      return JSON.parse(fs.readFileSync(KEYS_PATH, 'utf8'));
    }
  } catch {
    // ignore corrupt key store
  }
  return {};
}

function saveClientKey(ip, clientKey) {
  const keys = loadSavedKeys();
  keys[ip] = clientKey;
  fs.writeFileSync(KEYS_PATH, JSON.stringify(keys, null, 2), 'utf8');
}

function fetchText(url, timeoutMs = 2500) {
  return new Promise((resolve, reject) => {
    const req = http.get(url, { timeout: timeoutMs }, (res) => {
      let body = '';
      res.setEncoding('utf8');
      res.on('data', (d) => (body += d));
      res.on('end', () => resolve(body));
    });
    req.on('timeout', () => {
      req.destroy(new Error('HTTP timeout'));
    });
    req.on('error', reject);
  });
}

function extractXmlTag(xml, tag) {
  const match = xml.match(new RegExp(`<${tag}[^>]*>([\\s\\S]*?)</${tag}>`, 'i'));
  return match ? match[1].trim() : null;
}

function parseSsdpHeaders(raw) {
  const headers = {};
  for (const line of raw.split(/\r?\n/)) {
    const idx = line.indexOf(':');
    if (idx > 0) {
      headers[line.slice(0, idx).trim().toLowerCase()] = line.slice(idx + 1).trim();
    }
  }
  return headers;
}

async function discoverWebOsTvs(timeoutMs = 3500) {
  const targets = ['urn:lge-com:service:webos-second-screen:1', 'ssdp:all'];
  const foundByIp = new Map();

  await new Promise((resolve) => {
    const socket = dgram.createSocket({ type: 'udp4', reuseAddr: true });

    socket.on('message', (msg, rinfo) => {
      const text = msg.toString('utf8');
      const headers = parseSsdpHeaders(text);
      const st = headers.st || '';
      const usn = headers.usn || '';
      const server = headers.server || '';
      const isLg =
        st.includes('webos-second-screen') ||
        usn.includes('lge-com') ||
        server.toLowerCase().includes('webos');

      if (!isLg && !headers.location) return;
      if (!foundByIp.has(rinfo.address)) {
        foundByIp.set(rinfo.address, {
          ip: rinfo.address,
          location: headers.location || null,
          st,
          server,
          isLgHint: isLg,
        });
      }
    });

    socket.on('error', (err) => {
      console.warn(`SSDP warning: ${err.message}`);
    });

    socket.bind(0, () => {
      for (const st of targets) {
        const packet = Buffer.from(
          [
            'M-SEARCH * HTTP/1.1',
            'HOST: 239.255.255.250:1900',
            'MAN: "ssdp:discover"',
            'MX: 2',
            `ST: ${st}`,
            '',
            '',
          ].join('\r\n')
        );
        socket.send(packet, 1900, '239.255.255.250');
      }
    });

    setTimeout(() => {
      try {
        socket.close();
      } catch {
        // ignore
      }
      resolve();
    }, timeoutMs);
  });

  const results = [];
  for (const entry of foundByIp.values()) {
    let friendlyName = null;
    let modelName = null;
    let manufacturer = null;

    if (entry.location) {
      try {
        const xml = await fetchText(entry.location);
        friendlyName = extractXmlTag(xml, 'friendlyName');
        modelName = extractXmlTag(xml, 'modelName');
        manufacturer = extractXmlTag(xml, 'manufacturer');
      } catch {
        // ignore device description fetch failure
      }
    }

    const looksLikeLg =
      entry.isLgHint ||
      (manufacturer && manufacturer.toLowerCase().includes('lg')) ||
      (friendlyName && friendlyName.toLowerCase().includes('lg'));

    if (looksLikeLg) {
      results.push({
        ip: entry.ip,
        friendlyName: friendlyName || 'LG webOS TV',
        modelName: modelName || 'Unknown',
        manufacturer: manufacturer || 'LG Electronics',
        location: entry.location,
      });
    }
  }
  return results;
}

class SsapSession {
  constructor(url, verbose = false) {
    this.url = url;
    this.verbose = verbose;
    this.ws = null;
    this.seq = 1;
    this.pending = new Map();
    this.subscriptions = new Map();
  }

  connect() {
    return new Promise((resolve, reject) => {
      let settled = false;
      this.ws = new MinimalWebSocket(this.url, {
        rejectUnauthorized: false,
        timeoutMs: 6000,
        verbose: this.verbose,
      });

      this.ws.on('open', () => {
        settled = true;
        resolve();
      });

      this.ws.on('error', (err) => {
        if (!settled) {
          settled = true;
          reject(err);
        } else {
          console.error(`[WS Error] ${err.message}`);
        }
      });

      this.ws.on('message', (raw) => this.#onMessage(raw));
      this.ws.on('close', (code) => {
        if (!settled) {
          settled = true;
          reject(new Error(`Socket closed (${code}) before handshake`));
        }
        for (const p of this.pending.values()) {
          p.reject(new Error(`Socket closed (${code})`));
        }
        this.pending.clear();
      });
    });
  }

  #onMessage(raw) {
    let msg;
    try {
      msg = JSON.parse(raw);
    } catch {
      return;
    }

    if (msg.id && this.pending.has(msg.id)) {
      const { resolve, reject, persist } = this.pending.get(msg.id);
      if (msg.type === 'error') {
        this.pending.delete(msg.id);
        reject(new Error(msg.error || 'SSAP error'));
      } else if (msg.type === 'response') {
        if (!persist) this.pending.delete(msg.id);
        resolve(msg.payload ?? {});
      } else if (msg.type === 'registered') {
        this.pending.delete(msg.id);
        resolve(msg.payload ?? {});
      }
      return;
    }

    if (msg.id && this.subscriptions.has(msg.id)) {
      this.subscriptions.get(msg.id)(msg.payload ?? {});
    }
  }

  register(savedClientKey) {
    return new Promise((resolve, reject) => {
      const id = `reg_${this.seq++}`;
      const payload = {
        forcePairing: false,
        pairingType: 'PROMPT',
        manifest: WEBOS_MANIFEST,
      };
      if (savedClientKey) {
        payload['client-key'] = savedClientKey;
      }

      const timer = setTimeout(() => {
        this.pending.delete(id);
        reject(new Error('Pairing timed out (accept the prompt on the TV screen!)'));
      }, 45000);

      this.pending.set(id, {
        persist: true,
        resolve: (resPayload) => {
          if (resPayload['client-key']) {
            clearTimeout(timer);
            this.pending.delete(id);
            resolve(resPayload['client-key']);
          } else if (resPayload.pairingType === 'PROMPT') {
            console.log('>> Confirm the pairing prompt on your LG TV screen...');
          }
        },
        reject: (err) => {
          clearTimeout(timer);
          reject(err);
        },
      });

      this.ws.send(JSON.stringify({ id, type: 'register', payload }));
    });
  }

  request(uri, payload = {}, timeoutMs = 6000) {
    return new Promise((resolve, reject) => {
      const id = `req_${this.seq++}`;
      const timer = setTimeout(() => {
        this.pending.delete(id);
        reject(new Error(`Request timeout: ${uri}`));
      }, timeoutMs);

      this.pending.set(id, {
        persist: false,
        resolve: (data) => {
          clearTimeout(timer);
          resolve(data);
        },
        reject: (err) => {
          clearTimeout(timer);
          reject(err);
        },
      });

      this.ws.send(JSON.stringify({ id, type: 'request', uri, payload }));
    });
  }

  subscribe(uri, onEvent, payload = {}) {
    const id = `sub_${this.seq++}`;
    this.subscriptions.set(id, onEvent);
    this.ws.send(JSON.stringify({ id, type: 'subscribe', uri, payload }));
    return id;
  }

  close() {
    this.ws?.close();
  }
}

async function connectAuto(ip, port, forceTls, verbose = false) {
  const candidates = [];
  if (port) {
    const proto = forceTls || port === 3001 ? 'wss' : 'ws';
    candidates.push(`${proto}://${ip}:${port}`);
  } else if (forceTls) {
    candidates.push(`wss://${ip}:3001`, `ws://${ip}:3000`);
  } else {
    candidates.push(`wss://${ip}:3001`, `ws://${ip}:3000`);
  }

  let lastErr = null;
  for (const url of candidates) {
    console.log(`Trying ${url} ...`);
    const session = new SsapSession(url, verbose);
    try {
      await session.connect();
      console.log(`Connected to ${url}`);
      return { session, url };
    } catch (err) {
      lastErr = err;
      console.log(`  Failed (${err.message})`);
      session.close();
    }
  }
  console.log('\nTroubleshooting checklist:');
  console.log('  1. TV is turned ON and connected to the same Wi-Fi/LAN subnet as this PC.');
  console.log('  2. TV Settings -> Network -> "LG Connect Apps" is turned ON.');
  console.log('  3. Windows Firewall or router AP isolation is not blocking ports 3000/3001.');
  console.log('  4. Re-run with --verbose for low-level handshake diagnostics.');
  throw lastErr || new Error('Could not connect to LG webOS TV');
}

async function safeRequest(session, uri, payload = {}) {
  try {
    return { ok: true, data: await session.request(uri, payload) };
  } catch (err) {
    return { ok: false, error: err.message };
  }
}

async function openPointerSocket(socketPath) {
  return new Promise((resolve, reject) => {
    const ws = new MinimalWebSocket(socketPath, { rejectUnauthorized: false, timeoutMs: 5000 });
    ws.on('open', () => resolve(ws));
    ws.on('error', reject);
  });
}

function extractVolume(data) {
  const status = data?.volumeStatus ?? data;
  if (!status || typeof status.volume !== 'number') return null;
  return {
    volume: status.volume,
    muted: Boolean(status.muteStatus ?? status.muted ?? false),
  };
}

function sendPointerCommand(pointerWs, lines) {
  if (!pointerWs) {
    console.log('Pointer socket is not open');
    return;
  }
  pointerWs.send(`${lines.join('\n')}\n\n`);
}

async function run() {
  const args = parseArgs(process.argv.slice(2));
  if (args.help) {
    printHelp();
    return;
  }

  if (args.discover || !args.ip) {
    console.log('Searching for LG webOS TVs on local network (SSDP)...');
    const tvs = await discoverWebOsTvs();
    if (tvs.length === 0) {
      console.log('No LG webOS TVs discovered automatically.');
      console.log('Make sure TV is ON, on the same Wi-Fi/LAN, and "LG Connect Apps" is enabled.');
      console.log('Or pass IP manually: node probe.mjs --ip <TV_IP>');
      return;
    }

    console.log(`Found ${tvs.length} LG TV(s):`);
    tvs.forEach((tv, idx) => {
      console.log(`  [${idx + 1}] ${tv.friendlyName} (${tv.modelName}) @ ${tv.ip}`);
    });

    if (args.discover) return;
    args.ip = tvs[0].ip;
    console.log(`Using first discovered TV: ${args.ip}`);
  }

  const keys = loadSavedKeys();
  const { session, url } = await connectAuto(args.ip, args.port, args.tls, args.verbose);

  const clientKey = await session.register(keys[args.ip]);
  saveClientKey(args.ip, clientKey);
  console.log(`Paired successfully! client-key saved to ${path.basename(KEYS_PATH)}`);

  console.log('\nQuerying LG webOS capabilities...');
  const systemInfo = await safeRequest(session, 'ssap://system/getSystemInfo');
  const swInfo = await safeRequest(session, 'ssap://com.webos.service.update/getCurrentSWInformation');
  const launchPoints = await safeRequest(session, 'ssap://com.webos.applicationManager/listLaunchPoints');
  const inputs = await safeRequest(session, 'ssap://tv/getExternalInputList');
  const channels = await safeRequest(session, 'ssap://tv/getChannelList');
  const fgApp = await safeRequest(session, 'ssap://com.webos.applicationManager/getForegroundAppInfo');
  const volume = await safeRequest(session, 'ssap://audio/getVolume');
  const soundOutput = await safeRequest(session, 'ssap://audio/getSoundOutput');
  const serviceList = await safeRequest(session, 'ssap://api/getServiceList');
  const connectionInfo = await safeRequest(session, 'ssap://com.webos.service.connectionmanager/getinfo');
  const connectionStatus = await safeRequest(session, 'ssap://com.webos.service.connectionmanager/getstatus');

  const SETTINGS_CATEGORIES = {
    picture: ['pictureMode', 'backlight', 'brightness', 'contrast', 'energySaving'],
    sound: ['soundMode', 'soundOut'],
    option: ['country', 'audioGuidance'],
    network: ['deviceName'],
    time: ['sleepTimer'],
  };
  const settingsProbe = {};
  for (const [category, keysToQuery] of Object.entries(SETTINGS_CATEGORIES)) {
    let res = await safeRequest(session, 'ssap://settings/getSystemSettings', {
      category,
      keys: keysToQuery,
    });
    if (!res.ok) {
      const bareRes = await safeRequest(session, 'ssap://settings/getSystemSettings', {
        category,
      });
      if (bareRes.ok) {
        res = bareRes;
      }
    }
    settingsProbe[category] = res;
  }

  const pointerInfo = await safeRequest(
    session,
    'ssap://com.webos.service.networkinput/getPointerInputSocket'
  );

  let pointerWs = null;
  let pointerSocketOk = false;
  if (pointerInfo.ok && pointerInfo.data?.socketPath) {
    try {
      pointerWs = await openPointerSocket(pointerInfo.data.socketPath);
      pointerSocketOk = true;
    } catch (err) {
      console.warn(`Pointer socket failed to open: ${err.message}`);
    }
  }

  const report = {
    timestamp: new Date().toISOString(),
    endpoint: url,
    ip: args.ip,
    serialNumber: systemInfo.data?.serialNumber ?? null,
    systemInfo,
    swInfo,
    fgApp,
    volume,
    soundOutput,
    serviceList,
    connectionInfo,
    connectionStatus,
    settingsProbe,
    pointerSocketOk,
    pointerSocketPath: pointerInfo.data?.socketPath ?? null,
    inputs,
    launchPointsCount: launchPoints.data?.launchPoints?.length ?? 0,
    launchPointsSample: (launchPoints.data?.launchPoints ?? []).slice(0, 15).map((a) => ({
      id: a.id,
      title: a.title,
      icon: a.icon,
    })),
    channelsCount: channels.data?.channelList?.length ?? 0,
    channelsSample: (channels.data?.channelList ?? []).slice(0, 10).map((c) => ({
      channelId: c.channelId,
      channelNumber: c.channelNumber,
      channelName: c.channelName,
    })),
    full: {
      launchPoints: launchPoints.data,
      channels: channels.data,
    },
  };

  const parsedVol = volume.ok ? extractVolume(volume.data) : null;
  const servicesArr = serviceList.data?.services ?? [];
  const settingsSummary = Object.entries(settingsProbe)
    .map(([cat, r]) => `${cat}:${r.ok ? 'OK' : (r.error || 'ERR')}`)
    .join(', ');
  console.log('\n=== Summary ===');
  console.log('Model:       ', systemInfo.data?.modelName ?? swInfo.data?.model_name ?? 'N/A');
  console.log('Serial:      ', report.serialNumber ?? 'N/A');
  console.log(
    'webOS / FW:  ',
    swInfo.data ? `${swInfo.data.major_ver}.${swInfo.data.minor_ver}` : 'N/A'
  );
  console.log('Active App:  ', fgApp.data?.appId ?? 'N/A');
  console.log(
    'Volume:      ',
    parsedVol ? `${parsedVol.volume} (muted: ${parsedVol.muted})` : (volume.error || 'N/A')
  );
  console.log('Sound Out:   ', soundOutput.data?.soundOutput ?? (soundOutput.error || 'N/A'));
  console.log('Services:    ', serviceList.ok ? servicesArr.length : (serviceList.error || 'N/A'));
  console.log('Settings:    ', settingsSummary);
  console.log('Apps found:  ', report.launchPointsCount);
  console.log('Inputs:      ', (inputs.data?.devices ?? []).map((d) => `${d.id} (${d.label})`).join(', ') || 'None');
  console.log('Channels:    ', report.channelsCount);
  console.log('Pointer WS:  ', pointerSocketOk ? 'OPEN & READY' : 'UNAVAILABLE');

  if (!args.noDump) {
    fs.writeFileSync(REPORT_PATH, JSON.stringify(report, null, 2), 'utf8');
    console.log(`\nFull report saved to ${REPORT_PATH}`);
  }

  if (!args.interactive) {
    pointerWs?.close();
    session.close();
    return;
  }

  console.log('\nEntering interactive mode (type "quit" to exit)...');
  session.subscribe('ssap://com.webos.applicationManager/getForegroundAppInfo', (data) => {
    console.log(`[EVENT app] appId=${data.appId}`);
  });
  session.subscribe('ssap://audio/getVolume', (data) => {
    const vol = extractVolume(data);
    if (vol) {
      console.log(`[EVENT volume] volume=${vol.volume} muted=${vol.muted}`);
    }
  });
  session.subscribe('ssap://com.webos.service.ime/registerRemoteKeyboard', (data) => {
    console.log(`[EVENT keyboard] focus=${Boolean(data.focusChanged?.focus)}`);
  });

  const rl = readline.createInterface({ input: process.stdin, output: process.stdout, prompt: 'webos> ' });
  rl.prompt();

  rl.on('line', async (line) => {
    const trimmed = line.trim();
    if (!trimmed) {
      rl.prompt();
      return;
    }

    const [cmd, ...rest] = trimmed.split(' ');
    const argStr = rest.join(' ');

    try {
      if (cmd === 'quit' || cmd === 'exit') {
        rl.close();
        return;
      } else if (cmd === 'toast') {
        await session.request('ssap://system.notifications/createToast', { message: argStr || 'Hello!' });
      } else if (cmd === 'vol') {
        await session.request('ssap://audio/setVolume', { volume: Number(rest[0]) });
      } else if (cmd === 'mute') {
        await session.request('ssap://audio/setMute', { mute: rest[0] === 'on' });
      } else if (cmd === 'launch') {
        await session.request('ssap://system.launcher/launch', { id: rest[0] });
      } else if (cmd === 'input') {
        await session.request('ssap://tv/switchInput', { inputId: rest[0] });
      } else if (cmd === 'services') {
        const res = await session.request('ssap://api/getServiceList');
        const names = (res?.services ?? []).map((s) => `${s.name}@${s.version ?? '?'}`);
        console.log(`Services (${names.length}):`, names.join(', ') || 'None');
      } else if (cmd === 'settings') {
        const category = rest[0] || 'picture';
        const keys = rest[1] ? rest[1].split(',').map((k) => k.trim()).filter(Boolean) : undefined;
        const payload = keys && keys.length > 0 ? { category, keys } : { category };
        const res = await session.request('ssap://settings/getSystemSettings', payload);
        console.log(JSON.stringify(res, null, 2));
      } else if (cmd === 'store') {
        const appId = rest[0] || '';
        await session.request('ssap://system.launcher/launch', {
          id: 'com.webos.app.discovery',
          params: { query: `category/GAME_APPS/${appId}` },
        });
      } else if (cmd === 'browser') {
        const targetUrl = argStr || 'https://example.com';
        await session.request('ssap://system.launcher/launch', {
          id: 'com.webos.app.browser',
          params: { target: targetUrl },
        });
      } else if (cmd === 'key') {
        sendPointerCommand(pointerWs, ['type:button', `name:${(rest[0] || 'HOME').toUpperCase()}`]);
      } else if (cmd === 'move') {
        sendPointerCommand(pointerWs, [
          'type:move',
          `dx:${Number(rest[0] || 0)}`,
          `dy:${Number(rest[1] || 0)}`,
          'down:0',
        ]);
      } else if (cmd === 'click') {
        sendPointerCommand(pointerWs, ['type:click']);
      } else if (cmd === 'scroll') {
        sendPointerCommand(pointerWs, [
          'type:scroll',
          `dx:${Number(rest[0] || 0)}`,
          `dy:${Number(rest[1] || -120)}`,
        ]);
      } else if (cmd === 'text') {
        await session.request('ssap://com.webos.service.ime/insertText', { text: argStr, replace: 0 });
      } else if (cmd === 'enter') {
        await session.request('ssap://com.webos.service.ime/sendEnterKey');
      } else {
        console.log('Unknown command. Run with --help to see supported interactive commands.');
      }
    } catch (err) {
      console.error(`Command error: ${err.message}`);
    }
    rl.prompt();
  });

  rl.on('close', () => {
    pointerWs?.close();
    session.close();
    process.exit(0);
  });
}

run().catch((err) => {
  console.error(`Fatal: ${err.message}`);
  process.exit(1);
});
