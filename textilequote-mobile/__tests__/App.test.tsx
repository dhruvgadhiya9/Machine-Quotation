import React from 'react';
import ReactTestRenderer from 'react-test-renderer';
import App from '../App';

test('shows the sign-in screen when no session is stored', async () => {
  let tree: ReactTestRenderer.ReactTestRenderer | undefined;
  await ReactTestRenderer.act(async () => {
    tree = ReactTestRenderer.create(<App />);
  });
  const text = JSON.stringify(tree!.toJSON());
  expect(text).toContain('Sign in');
  expect(text).toContain('Server address');
});
