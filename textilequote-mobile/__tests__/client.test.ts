import { api, ApiError, setSession } from '../src/api/client';

const json = (status: number, body: unknown) => Promise.resolve({ ok: status < 400, status, json: async () => body } as Response);

afterEach(() => jest.restoreAllMocks());

test('unwraps the envelope and sends the bearer token', async () => {
  setSession({ server: 'https://api.example.test/', accessToken: 'A', refreshToken: 'R' });
  const fetchMock = jest.spyOn(global, 'fetch').mockImplementation(() => json(200, { success: true, data: { id: 1 } }));
  await expect(api.get('/quotations/1')).resolves.toEqual({ id: 1 });
  expect(fetchMock.mock.calls[0][0]).toBe('https://api.example.test/api/v1/quotations/1');
  expect((fetchMock.mock.calls[0][1]!.headers as Record<string, string>).Authorization).toBe('Bearer A');
});

test('refreshes an expired access token once and retries', async () => {
  setSession({ server: 'https://api.example.test', accessToken: 'old', refreshToken: 'R' });
  const fetchMock = jest.spyOn(global, 'fetch')
    .mockImplementationOnce(() => json(401, { success: false, message: 'expired' }))
    .mockImplementationOnce(() => json(200, { success: true, data: { accessToken: 'new', refreshToken: 'R2' } }))
    .mockImplementationOnce(() => json(200, { success: true, data: 'ok' }));
  await expect(api.get('/auth/me')).resolves.toBe('ok');
  expect((fetchMock.mock.calls[2][1]!.headers as Record<string, string>).Authorization).toBe('Bearer new');
});

test('turns error envelopes into ApiError with field errors', async () => {
  setSession({ server: 'https://api.example.test', accessToken: 'A' });
  jest.spyOn(global, 'fetch').mockImplementation(() => json(400, { success: false, message: 'Validation failed', errors: [{ field: 'items[0].quantity', message: 'Must be positive' }] }));
  const err = await api.post('/quotations/calculate', {}).catch((e) => e);
  expect(err).toBeInstanceOf(ApiError);
  expect(err.status).toBe(400);
  expect(err.fieldErrors[0].field).toBe('items[0].quantity');
});
