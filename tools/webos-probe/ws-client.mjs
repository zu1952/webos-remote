import net from 'node:net';
import tls from 'node:tls';
import crypto from 'node:crypto';
import { EventEmitter } from 'node:events';

const WS_GUID = '258EAFA5-E914-47DA-95CA-C5AB0DC85B11';

/**
 * Minimal RFC 6455 WebSocket client built on Node built-ins (net/tls/crypto).
 * Supports ws:// and wss:// (including self-signed LAN certificates).
 */
export class MinimalWebSocket extends EventEmitter {
  constructor(urlString, options = {}) {
    super();
    this.url = new URL(urlString);
    this.options = options;
    this.socket = null;
    this.buffer = Buffer.alloc(0);
    this.handshakeDone = false;
    this.closed = false;
    this.fragmentOpcode = null;
    this.fragmentChunks = [];
    this.timeoutMs = options.timeoutMs ?? 8000;
    this.verbose = Boolean(options.verbose);
    this.connectTimer = null;

    this.#connect();
  }

  #clearConnectTimer() {
    if (this.connectTimer) {
      clearTimeout(this.connectTimer);
      this.connectTimer = null;
    }
  }

  #connect() {
    const isTls = this.url.protocol === 'wss:';
    const host = this.url.hostname;
    const port = Number(this.url.port || (isTls ? 443 : 80));
    const path = `${this.url.pathname || '/'}${this.url.search || ''}`;

    const onConnect = () => {
      if (this.verbose) {
        console.log(`  [verbose] TCP/TLS connected to ${host}:${port}, sending WS upgrade`);
      }
      const key = crypto.randomBytes(16).toString('base64');
      this.expectedAccept = crypto
        .createHash('sha1')
        .update(key + WS_GUID)
        .digest('base64');

      const hostHeader = this.url.port ? `${host}:${port}` : host;
      const headers = [
        `GET ${path} HTTP/1.1`,
        `Host: ${hostHeader}`,
        'Upgrade: websocket',
        'Connection: Upgrade',
        `Sec-WebSocket-Key: ${key}`,
        'Sec-WebSocket-Version: 13',
        '',
        '',
      ].join('\r\n');

      this.socket.write(headers);
    };

    this.connectTimer = setTimeout(() => {
      if (!this.handshakeDone && !this.closed) {
        const err = new Error(`WebSocket connect timeout (${this.url.href})`);
        this.emit('error', err);
        this.close();
      }
    }, this.timeoutMs);

    if (isTls) {
      this.socket = tls.connect(
        {
          host,
          port,
          rejectUnauthorized: this.options.rejectUnauthorized ?? false,
          servername: net.isIP(host) ? undefined : host,
        },
        onConnect
      );
    } else {
      this.socket = net.connect({ host, port }, onConnect);
    }

    this.socket.setTimeout(this.timeoutMs, () => {
      if (!this.handshakeDone && !this.closed) {
        const err = new Error(`WebSocket connect timeout (${this.url.href})`);
        this.emit('error', err);
        this.close();
      }
    });

    this.socket.on('data', (chunk) => this.#onData(chunk));
    this.socket.on('error', (err) => {
      this.#clearConnectTimer();
      if (!this.closed) {
        this.emit('error', err);
      }
    });
    this.socket.on('close', (hadError) => {
      this.#clearConnectTimer();
      if (!this.closed) {
        if (!this.handshakeDone) {
          this.emit(
            'error',
            new Error(`Socket closed before WebSocket handshake completed (hadError=${hadError})`)
          );
        }
        this.closed = true;
        this.emit('close', hadError ? 1006 : 1000, '');
      }
    });
  }

  #onData(chunk) {
    this.buffer = Buffer.concat([this.buffer, chunk]);

    if (!this.handshakeDone) {
      const headerEnd = this.buffer.indexOf('\r\n\r\n');
      if (headerEnd === -1) return;

      const rawHeaders = this.buffer.subarray(0, headerEnd).toString('utf8');
      this.buffer = this.buffer.subarray(headerEnd + 4);

      const lines = rawHeaders.split('\r\n');
      const statusLine = lines[0] || '';
      if (this.verbose) {
        console.log(`  [verbose] HTTP response: ${statusLine}`);
      }
      if (!statusLine.includes('101')) {
        this.#clearConnectTimer();
        this.emit('error', new Error(`WebSocket upgrade failed: ${statusLine}`));
        this.close();
        return;
      }

      const headers = {};
      for (let i = 1; i < lines.length; i++) {
        const idx = lines[i].indexOf(':');
        if (idx > 0) {
          const k = lines[i].slice(0, idx).trim().toLowerCase();
          const v = lines[i].slice(idx + 1).trim();
          headers[k] = v;
        }
      }

      if (headers['sec-websocket-accept'] !== this.expectedAccept) {
        this.#clearConnectTimer();
        this.emit('error', new Error('Invalid Sec-WebSocket-Accept header'));
        this.close();
        return;
      }

      this.#clearConnectTimer();
      this.handshakeDone = true;
      this.socket.setTimeout(0);
      this.emit('open');
    }

    this.#drainFrames();
  }

  #drainFrames() {
    while (this.buffer.length >= 2) {
      const b0 = this.buffer[0];
      const b1 = this.buffer[1];
      const fin = (b0 & 0x80) !== 0;
      const opcode = b0 & 0x0f;
      const masked = (b1 & 0x80) !== 0;
      let payloadLen = b1 & 0x7f;
      let offset = 2;

      if (payloadLen === 126) {
        if (this.buffer.length < offset + 2) return;
        payloadLen = this.buffer.readUInt16BE(offset);
        offset += 2;
      } else if (payloadLen === 127) {
        if (this.buffer.length < offset + 8) return;
        const bigLen = this.buffer.readBigUInt64BE(offset);
        if (bigLen > BigInt(Number.MAX_SAFE_INTEGER)) {
          this.emit('error', new Error('Frame too large'));
          this.close();
          return;
        }
        payloadLen = Number(bigLen);
        offset += 8;
      }

      let maskKey = null;
      if (masked) {
        if (this.buffer.length < offset + 4) return;
        maskKey = this.buffer.subarray(offset, offset + 4);
        offset += 4;
      }

      if (this.buffer.length < offset + payloadLen) return;

      let payload = Buffer.from(this.buffer.subarray(offset, offset + payloadLen));
      this.buffer = this.buffer.subarray(offset + payloadLen);

      if (masked && maskKey) {
        for (let i = 0; i < payload.length; i++) {
          payload[i] ^= maskKey[i & 3];
        }
      }

      this.#handleFrame(fin, opcode, payload);
    }
  }

  #handleFrame(fin, opcode, payload) {
    // Control frames (ping=0x9, pong=0xA, close=0x8)
    if (opcode === 0x8) {
      const code = payload.length >= 2 ? payload.readUInt16BE(0) : 1000;
      const reason = payload.length > 2 ? payload.subarray(2).toString('utf8') : '';
      if (!this.closed) {
        this.#sendFrame(0x8, payload.subarray(0, 2));
        this.closed = true;
        this.socket.destroy();
        this.emit('close', code, reason);
      }
      return;
    }

    if (opcode === 0x9) {
      this.#sendFrame(0xA, payload);
      return;
    }

    if (opcode === 0xA) {
      return;
    }

    // Data frames (continuation=0x0, text=0x1, binary=0x2)
    if (opcode !== 0x0) {
      if (fin) {
        this.#emitData(opcode, payload);
      } else {
        this.fragmentOpcode = opcode;
        this.fragmentChunks = [payload];
      }
      return;
    }

    if (this.fragmentOpcode !== null) {
      this.fragmentChunks.push(payload);
      if (fin) {
        const full = Buffer.concat(this.fragmentChunks);
        const op = this.fragmentOpcode;
        this.fragmentOpcode = null;
        this.fragmentChunks = [];
        this.#emitData(op, full);
      }
    }
  }

  #emitData(opcode, payload) {
    if (opcode === 0x1) {
      this.emit('message', payload.toString('utf8'));
    } else if (opcode === 0x2) {
      this.emit('message', payload);
    }
  }

  send(data) {
    if (this.closed || !this.handshakeDone || !this.socket || this.socket.destroyed) {
      return false;
    }
    const isBinary = Buffer.isBuffer(data);
    const payload = isBinary ? data : Buffer.from(String(data), 'utf8');
    this.#sendFrame(isBinary ? 0x2 : 0x1, payload);
    return true;
  }

  #sendFrame(opcode, payload) {
    if (!this.socket || this.socket.destroyed) return;
    const len = payload.length;
    let headerLen = 2;
    if (len >= 126 && len <= 65535) headerLen += 2;
    else if (len > 65535) headerLen += 8;

    const maskKey = crypto.randomBytes(4);
    const frame = Buffer.allocUnsafe(headerLen + 4 + len);
    frame[0] = 0x80 | (opcode & 0x0f);

    let offset = 2;
    if (len < 126) {
      frame[1] = 0x80 | len;
    } else if (len <= 65535) {
      frame[1] = 0x80 | 126;
      frame.writeUInt16BE(len, 2);
      offset = 4;
    } else {
      frame[1] = 0x80 | 127;
      frame.writeBigUInt64BE(BigInt(len), 2);
      offset = 10;
    }

    maskKey.copy(frame, offset);
    offset += 4;
    for (let i = 0; i < len; i++) {
      frame[offset + i] = payload[i] ^ maskKey[i & 3];
    }

    this.socket.write(frame);
  }

  close() {
    this.#clearConnectTimer();
    if (this.closed) return;
    this.closed = true;
    try {
      if (this.handshakeDone && this.socket && !this.socket.destroyed) {
        this.#sendFrame(0x8, Buffer.alloc(0));
      }
      this.socket?.destroy();
    } catch {
      // Ignore close errors
    }
  }
}
