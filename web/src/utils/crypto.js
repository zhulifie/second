function pemToArrayBuffer(pem) {
  const b64 = pem.replace(/-----BEGIN PUBLIC KEY-----/, '')
    .replace(/-----END PUBLIC KEY-----/, '')
    .replace(/\s+/g, '')
  const binary = atob(b64)
  const bytes = new Uint8Array(binary.length)
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i)
  return bytes.buffer
}

function bytesToBase64(bytes) {
  let binary = ''
  bytes.forEach((b) => { binary += String.fromCharCode(b) })
  return btoa(binary)
}

function base64ToBytes(b64) {
  const binary = atob(b64)
  const bytes = new Uint8Array(binary.length)
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i)
  return bytes
}

export async function encryptRequest(publicKeyPem, plainObject) {
  const aesKey = crypto.getRandomValues(new Uint8Array(16))
  const iv = crypto.getRandomValues(new Uint8Array(12))
  const key = await crypto.subtle.importKey('raw', aesKey, 'AES-GCM', false, ['encrypt'])
  const encoded = new TextEncoder().encode(JSON.stringify(plainObject ?? {}))
  const cipherBuf = await crypto.subtle.encrypt({ name: 'AES-GCM', iv }, key, encoded)
  const combined = new Uint8Array(iv.length + cipherBuf.byteLength)
  combined.set(iv, 0)
  combined.set(new Uint8Array(cipherBuf), iv.length)
  const payload = bytesToBase64(combined)

  const publicKey = await crypto.subtle.importKey(
    'spki',
    pemToArrayBuffer(publicKeyPem),
    { name: 'RSA-OAEP', hash: 'SHA-256' },
    false,
    ['encrypt']
  )
  const encryptedKey = await crypto.subtle.encrypt({ name: 'RSA-OAEP' }, publicKey, aesKey)
  const aesKeyHeader = bytesToBase64(new Uint8Array(encryptedKey))

  return {
    body: { payload },
    headers: {
      'X-AES-Key': aesKeyHeader,
      'X-Timestamp': String(Math.floor(Date.now() / 1000)),
      'X-Nonce': crypto.randomUUID()
    },
    aesKey
  }
}

export async function decryptPayload(aesKeyBytes, payloadB64) {
  const all = base64ToBytes(payloadB64)
  const iv = all.slice(0, 12)
  const data = all.slice(12)
  const key = await crypto.subtle.importKey('raw', aesKeyBytes, 'AES-GCM', false, ['decrypt'])
  const plainBuf = await crypto.subtle.decrypt({ name: 'AES-GCM', iv }, key, data)
  return JSON.parse(new TextDecoder().decode(plainBuf))
}
