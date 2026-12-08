import { ApiError } from './errors';

function fromBase64(value: string): Uint8Array {
  try {
    return Uint8Array.from(atob(value), (c) => c.charCodeAt(0));
  } catch {
    throw new ApiError(500, 'invalid_server_configuration', 'Clave de cifrado no válida');
  }
}

export async function encryptToken(value: string, keyBase64: string): Promise<string> {
  const bytes = fromBase64(keyBase64);
  if (bytes.byteLength !== 32) throw new ApiError(500, 'invalid_server_configuration', 'FCM_TOKEN_KEY debe contener 32 bytes');
  const raw = Uint8Array.from(bytes).buffer;
  const key = await crypto.subtle.importKey('raw', raw, 'AES-GCM', false, ['encrypt']);
  const iv = crypto.getRandomValues(new Uint8Array(12));
  const encrypted = new Uint8Array(await crypto.subtle.encrypt({ name: 'AES-GCM', iv }, key, new TextEncoder().encode(value)));
  return btoa(String.fromCharCode(...iv, ...encrypted));
}

export async function decryptToken(value: string, keyBase64: string): Promise<string> {
  const bytes = fromBase64(keyBase64);
  if (bytes.byteLength !== 32) throw new ApiError(500, 'invalid_server_configuration', 'FCM_TOKEN_KEY debe contener 32 bytes');
  const packed = fromBase64(value);
  const iv = Uint8Array.from(packed.slice(0, 12));
  const encrypted = Uint8Array.from(packed.slice(12));
  const key = await crypto.subtle.importKey('raw', Uint8Array.from(bytes).buffer, 'AES-GCM', false, ['decrypt']);
  const decrypted = await crypto.subtle.decrypt({ name: 'AES-GCM', iv }, key, encrypted.buffer);
  return new TextDecoder().decode(decrypted);
}

