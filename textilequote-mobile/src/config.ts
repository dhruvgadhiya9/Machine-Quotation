/**
 * Server address used until the user enters another on the sign-in screen (stored with the session).
 * 10.0.2.2 is the host machine as seen from the Android emulator. Release builds only allow HTTPS
 * servers; point the app at your deployed API, e.g. https://api.your-domain.com.
 */
export const DEFAULT_SERVER_URL = __DEV__ ? 'http://10.0.2.2:8080' : '';
export const APP_NAME = 'TextileQuote';
