import crypto from "node:crypto";
import fs from "node:fs";
import { pathToFileURL } from "node:url";

function base64Url(input) {
  const buf = Buffer.isBuffer(input) ? input : Buffer.from(input, "utf8");
  return buf.toString("base64").replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

export function createAscJwt({ keyId, issuerId, privateKeyPem, nowSec = Math.floor(Date.now() / 1000) }) {
  if (!keyId || !issuerId || !privateKeyPem) {
    throw new Error("keyId, issuerId, and privateKeyPem are required");
  }
  const header = base64Url(JSON.stringify({ alg: "ES256", kid: keyId, typ: "JWT" }));
  const payload = base64Url(
    JSON.stringify({
      iss: issuerId,
      iat: nowSec,
      exp: nowSec + 600,
      aud: "appstoreconnect-v1",
    })
  );
  const signingInput = `${header}.${payload}`;
  const signature = crypto.sign("sha256", Buffer.from(signingInput, "utf8"), {
    key: privateKeyPem,
    dsaEncoding: "ieee-p1363",
  });
  return `${signingInput}.${base64Url(signature)}`;
}

export function computeNextBuildNumber(versions) {
  let max = 0;
  for (const raw of versions) {
    const str = String(raw ?? "").trim();
    if (/^\d+$/.test(str)) {
      const n = Number.parseInt(str, 10);
      if (Number.isSafeInteger(n) && n > max) {
        max = n;
      }
    }
  }
  return max + 1;
}

function parseArgs(argv) {
  const args = {};
  for (let i = 0; i < argv.length; i += 1) {
    const cur = argv[i];
    if (cur.startsWith("--") && i + 1 < argv.length) {
      args[cur.slice(2)] = argv[i + 1];
      i += 1;
    }
  }
  return args;
}

async function fetchJson(url, jwt) {
  const res = await fetch(url, {
    headers: {
      Authorization: `Bearer ${jwt}`,
      Accept: "application/json",
    },
  });
  const text = await res.text();
  if (!res.ok) {
    throw new Error(`App Store Connect API ${res.status} for ${url}: ${text}`);
  }
  return JSON.parse(text);
}

async function main() {
  const args = parseArgs(process.argv.slice(2));
  const keyPath = args.key;
  const keyId = args["key-id"];
  const issuerId = args["issuer-id"];
  const bundleId = args["bundle-id"];
  const version = args.version;

  if (!keyPath || !keyId || !issuerId || !bundleId || !version) {
    throw new Error("Usage: ios-next-build-number.mjs --key <p8> --key-id <id> --issuer-id <iss> --bundle-id <bid> --version <ver>");
  }

  const privateKeyPem = fs.readFileSync(keyPath, "utf8");
  const jwt = createAscJwt({ keyId, issuerId, privateKeyPem });

  const appUrl = `https://api.appstoreconnect.apple.com/v1/apps?filter[bundleId]=${encodeURIComponent(bundleId)}&fields[apps]=bundleId`;
  const appJson = await fetchJson(appUrl, jwt);
  const appId = appJson?.data?.[0]?.id;
  if (!appId) {
    throw new Error(`No App Store Connect app found for bundleId=${bundleId}`);
  }

  const buildVersions = [];
  let nextUrl =
    `https://api.appstoreconnect.apple.com/v1/builds` +
    `?filter[app]=${encodeURIComponent(appId)}` +
    `&filter[preReleaseVersion.version]=${encodeURIComponent(version)}` +
    `&fields[builds]=version&limit=200`;

  while (nextUrl) {
    const buildsJson = await fetchJson(nextUrl, jwt);
    for (const item of buildsJson?.data ?? []) {
      if (item?.attributes?.version != null) {
        buildVersions.push(String(item.attributes.version));
      }
    }
    nextUrl = buildsJson?.links?.next || null;
  }

  const nextBuild = computeNextBuildNumber(buildVersions);
  console.error(
    `[ios-next-build-number] bundleId=${bundleId} version=${version} existingBuilds=[${buildVersions.join(", ")}] -> next=${nextBuild}`
  );
  process.stdout.write(`${nextBuild}\n`);
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  main().catch((err) => {
    console.error(`[ios-next-build-number] ${err?.stack || err}`);
    process.exit(1);
  });
}
