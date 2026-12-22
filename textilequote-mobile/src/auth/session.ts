import * as Keychain from 'react-native-keychain';

/** Tokens and server address, kept in the Android Keystore / iOS Keychain, never in plain storage. */
export interface StoredSession {
  server: string;
  accessToken?: string;
  refreshToken?: string;
}

const SERVICE = 'textilequote.session';

export async function loadSession(): Promise<StoredSession | null> {
  try {
    const creds = await Keychain.getGenericPassword({ service: SERVICE });
    if (!creds) return null;
    return JSON.parse(creds.password) as StoredSession;
  } catch {
    return null;
  }
}

export async function saveSession(session: StoredSession): Promise<void> {
  await Keychain.setGenericPassword('session', JSON.stringify(session), {
    service: SERVICE,
    accessible: Keychain.ACCESSIBLE.WHEN_UNLOCKED_THIS_DEVICE_ONLY,
  });
}

export async function clearTokens(server: string): Promise<void> {
  await saveSession({ server });
}
