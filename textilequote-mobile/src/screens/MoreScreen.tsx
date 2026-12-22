import React from 'react';
import { Alert, Text } from 'react-native';
import { useAuth } from '../auth/AuthContext';
import { useNav } from '../nav/Navigator';
import { Button, Card, Row, Screen, styles } from '../ui/components';

export function MoreScreen() {
  const { user, server, signOut, can } = useAuth();
  const nav = useNav();
  return (
    <Screen>
      <Card title="Signed in">
        <Text style={styles.itemTitle}>{user?.fullName}</Text>
        <Row label="Email" value={user?.email} />
        <Row label="Role" value={user?.roleName} />
        <Row label="Company" value={user?.company.name} />
        <Row label="Server" value={server} />
      </Card>
      {can('APPROVE_QUOTATIONS') ? <Button variant="secondary" title="Approvals" onPress={() => nav.push({ name: 'Approvals' })} /> : null}
      <Button variant="danger" title="Sign out" onPress={() => Alert.alert('Sign out?', 'You will need your password to sign in again.', [
        { text: 'Cancel', style: 'cancel' }, { text: 'Sign out', style: 'destructive', onPress: () => signOut() },
      ])} />
      <Text style={[styles.muted, styles.spaceTop]}>Company settings, employees, reports and templates are managed in the web app.</Text>
    </Screen>
  );
}
