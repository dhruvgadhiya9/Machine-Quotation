import React, { useState } from 'react';
import { Alert, Linking, Modal, Share, Text, View } from 'react-native';
import { api, errorMessage } from '../api/client';
import type { Approval, Quotation, QuotationStatus } from '../api/types';
import { useNav } from '../nav/Navigator';
import { Button, Card, ErrorView, Field, Loading, Row, Screen, StatusBadge, styles } from '../ui/components';
import { formatDate, formatMoney, formatQty, statusLabel } from '../utils/format';
import { useLoad } from '../utils/useLoad';

type Prompt = { title: string; label: string; required: boolean; ok: string; run: (text: string) => Promise<Quotation> } | null;

export function QuotationDetailScreen({ id }: { id: number }) {
  const nav = useNav();
  const { data: q, setData, error, loading, reload } = useLoad(() => api.get<Quotation>(`/quotations/${id}`), [id]);
  const approvals = useLoad(
    () => (q?.status === 'PENDING_APPROVAL' ? api.get<Approval[]>(`/quotations/${id}/approvals`) : Promise.resolve([] as Approval[])),
    [id, q?.status],
  );
  const [busy, setBusy] = useState(false);
  const [prompt, setPrompt] = useState<Prompt>(null);
  const [text, setText] = useState('');

  if (loading && !q) return <Loading />;
  if (error || !q) return <ErrorView message={error ?? 'Not found'} onRetry={reload} />;
  const a = q.actions;
  const v = q.current;
  const pending = approvals.data?.find((x) => x.status === 'PENDING');

  const run = async (fn: () => Promise<Quotation>, done: string) => {
    setBusy(true);
    try {
      setData(await fn());
      Alert.alert(done);
      return true;
    } catch (e) {
      Alert.alert('Not done', errorMessage(e));
      return false;
    } finally {
      setBusy(false);
    }
  };
  const confirm = (title: string, message: string, fn: () => Promise<Quotation>, done: string) =>
    Alert.alert(title, message, [{ text: 'Cancel', style: 'cancel' }, { text: 'Continue', onPress: () => run(fn, done) }]);
  const ask = (p: NonNullable<Prompt>) => { setText(''); setPrompt(p); };
  const setStatus = (status: QuotationStatus, comment?: string) => api.post<Quotation>(`/quotations/${q.id}/status`, { status, comment });

  const shareLink = async (open: boolean) => {
    setBusy(true);
    try {
      const link = await api.post<{ url: string; expiresAt: string }>(`/quotations/${q.id}/share`, { days: 7 });
      if (open) await Linking.openURL(link.url);
      else await Share.share({ title: q.quotationNumber, message: `Quotation ${q.quotationNumber} from ${q.createdBy.name}: ${link.url}` });
    } catch (e) {
      Alert.alert('Could not create the link', errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <Screen>
      <Card>
        <View style={{ flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' }}>
          <Text style={styles.h1}>{q.quotationNumber}</Text>
          <StatusBadge status={q.status} />
        </View>
        <Text style={styles.muted}>V{q.currentVersionNo}{v.locked ? ' · issued' : ' · draft'} · by {q.createdBy.name}</Text>
        <Row label="Customer" value={v.customerName} />
        <Row label="Date" value={formatDate(v.quotationDate)} />
        <Row label="Valid until" value={formatDate(v.validUntil)} />
        <Row label="Tax" value={statusLabel(v.taxTreatment)} />
      </Card>

      <Card title="Items">
        {v.items.map((i) => (
          <View key={i.lineNo} style={{ paddingVertical: 6, borderBottomWidth: 0.5, borderBottomColor: '#e3e6eb' }}>
            <Text style={styles.itemTitle}>{i.lineNo}. {i.name}</Text>
            <Text style={styles.muted}>{formatQty(i.quantity)} {i.unit ?? ''} × {formatMoney(i.unitPrice, v.currency)}{Number(i.gstRate) > 0 ? ` · GST ${formatQty(i.gstRate)}%` : ''}</Text>
            <Row label="Amount" value={formatMoney(i.totalAmount, v.currency)} />
          </View>
        ))}
      </Card>

      <Card title="Totals (calculated by the server)">
        <Row label="Sub total" value={formatMoney(v.totals.subTotal, v.currency)} />
        {Number(v.totals.totalDiscount) > 0 ? <Row label="Discount" value={`- ${formatMoney(v.totals.totalDiscount, v.currency)}`} /> : null}
        <Row label="Taxable value" value={formatMoney(v.totals.taxableAmount, v.currency)} />
        {Number(v.totals.cgstTotal) > 0 ? <Row label="CGST" value={formatMoney(v.totals.cgstTotal, v.currency)} /> : null}
        {Number(v.totals.sgstTotal) > 0 ? <Row label="SGST" value={formatMoney(v.totals.sgstTotal, v.currency)} /> : null}
        {Number(v.totals.igstTotal) > 0 ? <Row label="IGST" value={formatMoney(v.totals.igstTotal, v.currency)} /> : null}
        {Number(v.totals.roundOff) !== 0 ? <Row label="Round off" value={formatMoney(v.totals.roundOff, v.currency)} /> : null}
        <Row label="Grand total" value={formatMoney(v.totals.grandTotal, v.currency)} bold />
        <Text style={[styles.muted, styles.spaceTop]}>{v.totals.amountInWords}</Text>
      </Card>

      {v.paymentTerms || v.deliveryTerms || v.warrantyTerms ? (
        <Card title="Terms">
          {v.paymentTerms ? <Row label="Payment" value={v.paymentTerms} /> : null}
          {v.deliveryTerms ? <Row label="Delivery" value={v.deliveryTerms} /> : null}
          {v.warrantyTerms ? <Row label="Warranty" value={v.warrantyTerms} /> : null}
          {v.installationTerms ? <Row label="Installation" value={v.installationTerms} /> : null}
        </Card>
      ) : null}

      <Card title="Actions">
        {a.canEdit ? <Button title="Edit draft" onPress={() => nav.push({ name: 'QuotationBuilder', id: q.id })} /> : null}
        {a.canSubmit ? <Button title="Submit for approval" loading={busy} onPress={() => ask({ title: 'Submit for approval', label: 'Comment (optional)', required: false, ok: 'Submit', run: (c) => api.post<Quotation>(`/quotations/${q.id}/submit`, { comment: c || undefined }) })} /> : null}
        {a.canApprove && pending?.canDecide ? (
          <>
            <Button title="Approve" loading={busy} onPress={() => ask({ title: 'Approve', label: 'Comment (optional)', required: false, ok: 'Approve', run: (c) => api.post<Quotation>(`/approvals/${pending.id}/approve`, { comment: c || undefined }) })} />
            <Button title="Reject" variant="danger" loading={busy} onPress={() => ask({ title: 'Reject and return to draft', label: 'Reason', required: true, ok: 'Reject', run: (c) => api.post<Quotation>(`/approvals/${pending.id}/reject`, { reason: c }) })} />
          </>
        ) : null}
        {a.canIssue ? <Button title="Issue quotation" loading={busy} onPress={() => confirm('Issue quotation?', 'The version is frozen and its PDF is generated. Later changes need a revision.', () => api.post<Quotation>(`/quotations/${q.id}/issue`), 'Quotation issued')} /> : null}
        {a.canDownload && v.locked ? (
          <>
            <Button title="Open PDF" variant="secondary" loading={busy} onPress={() => shareLink(true)} />
            <Button title="Share PDF link" variant="secondary" loading={busy} onPress={() => shareLink(false)} />
          </>
        ) : null}
        {a.canMarkSent ? <Button title="Mark as sent" variant="secondary" loading={busy} onPress={() => run(() => setStatus('SENT'), 'Marked as sent')} /> : null}
        {a.canRecordOutcome ? (
          <>
            <Button title="Customer accepted" variant="secondary" loading={busy} onPress={() => ask({ title: 'Customer accepted', label: 'Comment (e.g. PO number)', required: false, ok: 'Save', run: (c) => setStatus('ACCEPTED', c || undefined) })} />
            <Button title="Customer rejected" variant="secondary" loading={busy} onPress={() => ask({ title: 'Customer rejected', label: 'Reason', required: true, ok: 'Save', run: (c) => setStatus('REJECTED', c) })} />
          </>
        ) : null}
        {a.canRevise ? <Button title={`Create revision V${q.currentVersionNo + 1}`} variant="secondary" loading={busy} onPress={() => confirm('Create revision?', 'The issued version stays unchanged; the revision starts as an editable copy.', () => api.post<Quotation>(`/quotations/${q.id}/revise`), 'Revision created')} /> : null}
        {a.canCancel ? <Button title="Cancel quotation" variant="danger" loading={busy} onPress={() => ask({ title: 'Cancel quotation', label: 'Reason', required: true, ok: 'Cancel quotation', run: (c) => api.post<Quotation>(`/quotations/${q.id}/cancel`, { reason: c }) })} /> : null}
        {!Object.values(a).some(Boolean) ? <Text style={styles.muted}>No actions available for you on this quotation.</Text> : null}
      </Card>

      <Modal visible={!!prompt} transparent animationType="fade" onRequestClose={() => setPrompt(null)}>
        <View style={{ flex: 1, backgroundColor: 'rgba(0,0,0,0.4)', justifyContent: 'center', padding: 24 }}>
          <Card>
            <Text style={[styles.itemTitle, { marginBottom: 8 }]}>{prompt?.title}</Text>
            <Field label={prompt?.label ?? ''} value={text} onChangeText={setText} multiline maxLength={2000} />
            <Button title={prompt?.ok ?? 'OK'} disabled={!!prompt?.required && !text.trim()} loading={busy}
              onPress={async () => { if (prompt && (await run(() => prompt.run(text.trim()), 'Done'))) setPrompt(null); }} />
            <Button title="Close" variant="secondary" onPress={() => setPrompt(null)} />
          </Card>
        </View>
      </Modal>
    </Screen>
  );
}
