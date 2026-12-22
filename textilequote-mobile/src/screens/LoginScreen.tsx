import React, { useState } from 'react';
import { KeyboardAvoidingView, Platform, Text, View } from 'react-native';
import { useAuth } from '../auth/AuthContext';
import { errorMessage } from '../api/client';
import { Button, Card, Field, Screen, styles } from '../ui/components';
import { colors } from '../ui/theme';
import { APP_NAME } from '../config';

export function LoginScreen() {
  const { signIn, server: savedServer } = useAuth();
  const [server, setServer] = useState(savedServer);
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const submit = async () => {
    setError(null);
    if (!/^https?:\/\/\S+$/.test(server.trim())) return setError('Enter the server address, for example https://api.your-company.com');
    if (!email.trim() || !password) return setError('Enter your email and password');
    setBusy(true);
    try {
      await signIn(server, email, password);
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <KeyboardAvoidingView style={styles.flex} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
      <Screen>
        <View style={{ marginTop: 48, marginBottom: 24 }}>
          <Text style={[styles.h1, { color: colors.primary, fontSize: 28 }]}>{APP_NAME}</Text>
          <Text style={styles.muted}>Quotations for textile machinery dealers</Text>
        </View>
        <Card>
          <Field label="Server address" value={server} onChangeText={setServer} autoCapitalize="none" autoCorrect={false} keyboardType="url" />
          <Field label="Email" value={email} onChangeText={setEmail} autoCapitalize="none" autoComplete="email" keyboardType="email-address" />
          <Field label="Password" value={password} onChangeText={setPassword} secureTextEntry autoComplete="password" onSubmitEditing={submit} />
          {error ? <Text style={[styles.error, { marginBottom: 8 }]}>{error}</Text> : null}
          <Button title="Sign in" onPress={submit} loading={busy} />
          <Text style={[styles.muted, styles.spaceTop]}>New company? Register on the web app, then sign in here. Forgotten passwords are reset from the web app.</Text>
        </Card>
      </Screen>
    </KeyboardAvoidingView>
  );
}
