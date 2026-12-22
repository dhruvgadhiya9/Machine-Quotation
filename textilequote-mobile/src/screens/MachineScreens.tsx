import React, { useState } from 'react';
import { Alert, FlatList, Image, PermissionsAndroid, Platform, RefreshControl, ScrollView, Text, TextInput, View } from 'react-native';
import { launchCamera, launchImageLibrary, type Asset } from 'react-native-image-picker';
import { api, errorMessage, type Page } from '../api/client';
import type { Machine, MachineSummary } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { useNav } from '../nav/Navigator';
import { Button, Card, Empty, ErrorView, ListItem, Loading, Row, Screen, styles } from '../ui/components';
import { colors } from '../ui/theme';
import { formatMoney, formatQty } from '../utils/format';
import { useLoad } from '../utils/useLoad';

export function MachineListScreen() {
  const nav = useNav();
  const [q, setQ] = useState('');
  const [search, setSearch] = useState('');
  const { data, error, loading, reload } = useLoad(() => api.get<Page<MachineSummary>>('/machines', { q: search, size: 50 }), [search]);
  return (
    <View style={styles.flex}>
      <TextInput style={styles.search} placeholder="Search name, model, brand" placeholderTextColor={colors.muted} value={q}
        onChangeText={setQ} onSubmitEditing={() => setSearch(q.trim())} returnKeyType="search" />
      {error ? <ErrorView message={error} onRetry={reload} /> : (
        <FlatList
          data={data?.content ?? []}
          keyExtractor={(m) => String(m.id)}
          refreshControl={<RefreshControl refreshing={loading} onRefresh={reload} />}
          ListEmptyComponent={!loading ? <Empty text="No machines found" /> : undefined}
          renderItem={({ item }) => (
            <ListItem title={item.name} subtitle={`${item.category.name}${item.brand ? ` · ${item.brand}` : ''}${item.modelNumber ? ` · ${item.modelNumber}` : ''}${item.status === 'INACTIVE' ? ' · inactive' : ''}`}
              right={<Text style={styles.text}>{formatMoney(item.standardPrice, item.currency)}</Text>}
              onPress={() => nav.push({ name: 'MachineDetail', id: item.id })} />
          )}
        />
      )}
    </View>
  );
}

async function cameraAllowed(): Promise<boolean> {
  if (Platform.OS !== 'android') return true;
  const result = await PermissionsAndroid.request(PermissionsAndroid.PERMISSIONS.CAMERA, {
    title: 'Camera', message: 'Allow the camera to photograph machines for the catalogue.', buttonPositive: 'Allow',
  });
  return result === PermissionsAndroid.RESULTS.GRANTED;
}

export function MachineDetailScreen({ id }: { id: number }) {
  const { can } = useAuth();
  const { data: m, setData, error, loading, reload } = useLoad(() => api.get<Machine>(`/machines/${id}`), [id]);
  const [uploading, setUploading] = useState(false);

  const upload = async (asset: Asset) => {
    if (!asset.uri) return;
    setUploading(true);
    try {
      const form = new FormData();
      form.append('file', { uri: asset.uri, name: asset.fileName ?? 'machine.jpg', type: asset.type ?? 'image/jpeg' } as unknown as Blob);
      setData(await api.upload<Machine>(`/machines/${id}/images`, form));
      Alert.alert('Image uploaded');
    } catch (e) {
      Alert.alert('Upload failed', errorMessage(e));
    } finally {
      setUploading(false);
    }
  };
  const pick = async (source: 'camera' | 'gallery') => {
    if (source === 'camera' && !(await cameraAllowed())) return Alert.alert('Camera permission was denied');
    const options = { mediaType: 'photo' as const, quality: 0.8 as const, maxWidth: 2000, maxHeight: 2000 };
    const res = source === 'camera' ? await launchCamera(options) : await launchImageLibrary(options);
    if (res.didCancel) return;
    if (res.errorCode) return Alert.alert('Could not get the image', res.errorMessage ?? res.errorCode);
    if (res.assets?.[0]) await upload(res.assets[0]);
  };

  if (loading && !m) return <Loading />;
  if (error || !m) return <ErrorView message={error ?? 'Not found'} onRetry={reload} />;
  const specs = m.specifications.filter((s) => s.active && s.displayValue);
  return (
    <Screen>
      {m.images.length ? (
        <ScrollView horizontal style={{ marginBottom: 12 }}>
          {m.images.filter((i) => i.url).map((i) => (
            <Image key={i.id} source={{ uri: i.url }} accessibilityLabel={i.caption ?? m.name}
              style={{ width: 240, height: 170, borderRadius: 8, marginRight: 8, backgroundColor: colors.border }} resizeMode="cover" />
          ))}
        </ScrollView>
      ) : null}
      <Card>
        <Text style={styles.h1}>{m.name}</Text>
        <Text style={styles.muted}>{m.machineCode} · {m.category.name}{m.status === 'INACTIVE' ? ' · inactive' : ''}</Text>
        <Row label="Brand" value={m.brand} />
        <Row label="Model" value={m.modelNumber} />
        <Row label="Price" value={`${formatMoney(m.standardPrice, m.currency)} ${m.pricingType === 'TAX_INCLUSIVE' ? 'incl. GST' : '+ GST'}`} />
        <Row label="GST" value={`${formatQty(m.gstRate)}%`} />
        <Row label="HSN" value={m.hsnCode} />
        {m.description ? <Text style={[styles.text, styles.spaceTop]}>{m.description}</Text> : null}
      </Card>
      {specs.length ? <Card title="Specifications">{specs.map((s) => <Row key={s.fieldId} label={s.label} value={s.displayValue} />)}</Card> : null}
      {can('UPDATE_MACHINES') ? (
        <Card title="Add photo">
          <Button title="Take photo" loading={uploading} onPress={() => pick('camera')} />
          <Button title="Choose from gallery" variant="secondary" loading={uploading} onPress={() => pick('gallery')} />
          <Text style={styles.muted}>JPEG or PNG, up to the catalogue's size limit. Up to 20 images per machine.</Text>
        </Card>
      ) : null}
    </Screen>
  );
}
