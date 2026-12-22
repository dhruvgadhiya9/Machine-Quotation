/* Native modules are not available under Jest. */
jest.mock('react-native-keychain', () => {
  let stored = null;
  return {
    ACCESSIBLE: { WHEN_UNLOCKED_THIS_DEVICE_ONLY: 'WHEN_UNLOCKED_THIS_DEVICE_ONLY' },
    getGenericPassword: jest.fn(async () => stored),
    setGenericPassword: jest.fn(async (username, password) => {
      stored = { username, password };
      return true;
    }),
  };
});
jest.mock('react-native-image-picker', () => ({ launchCamera: jest.fn(), launchImageLibrary: jest.fn() }));
jest.mock('react-native-safe-area-context', () => require('react-native-safe-area-context/jest/mock').default);
