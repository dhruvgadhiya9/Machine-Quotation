# Quotation Workflow

## Builder steps

1. **Customer** – search & select customer, pick billing and shipping address. A new customer can be
   created in a modal without losing the draft.
2. **Machines** – search/filter catalogue, view images & details, select machines; specifications
   and linked accessories load automatically.
3. **Items** – quantity, unit, catalogue price (read-only), selling price, discount (none / % / fixed),
   GST classification & rate, description, specifications. Extra lines: installation,
   transportation, packing, other charges (each with its own tax configuration).
4. **Pricing** – document discount, supply type (domestic / SEZ / export, with or without IGST),
   rounding. Totals are always calculated by the backend (`POST /quotations/calculate`).
5. **Terms** – payment, delivery, warranty, installation, validity, other conditions,
   customer-visible and internal notes.
6. **Preview** – full on-screen preview and a draft PDF (watermarked `DRAFT`).
7. **Save / submit / approve / issue**.

## Statuses

```
DRAFT ──submit──► PENDING_APPROVAL ──approve──► APPROVED ──issue──► ISSUED ──mark sent──► SENT
  │                    │ reject (back to DRAFT)                        │                   │
  └──issue (if allowed)┴───────────────────────────────────────────────┘                   ▼
                                                                    VIEWED ─► ACCEPTED / REJECTED
ISSUED / SENT / VIEWED ──(valid_until passed)──► EXPIRED
Any non-terminal ──cancel──► CANCELLED
ISSUED / SENT / VIEWED / REJECTED / EXPIRED ──revise──► new version in DRAFT
```

`ISSUED` was added to the status list from the brief: it marks a frozen version with its final PDF
before it has been shared. `ACCEPTED` and `CANCELLED` are terminal.

### Issue rules

* From `DRAFT`: user needs `ISSUE_QUOTATIONS`, and either the company does not require approval or
  the user also holds `APPROVE_QUOTATIONS`.
* From `APPROVED`: user needs `ISSUE_QUOTATIONS` or is the quotation's creator.
* Issuing freezes the version: an immutable JSON snapshot (company branding, customer, addresses,
  items, specs, accessories, prices, taxes, terms) is stored, the PDF is rendered from that
  snapshot, stored in object storage with its SHA-256 hash and never regenerated.

## Revisions

`QT-2026-0001 V1 → V2 → V3`. Revising copies the latest version's content into a new DRAFT version.
Older versions are never updated (enforced in the service layer: any write to a locked version
throws). Optimistic locking (`@Version`) on quotations and versions rejects concurrent edits with 409.

## Numbering

`<prefix>-<year>-<seq 4 digits>` per company per calendar year of the quotation date, generated from
the `document_sequences` table under a pessimistic row lock in the same transaction that creates the
quotation. Never derived from a row count.

## Approval

Submitting creates a `quotation_approvals` row (optionally with a chosen approver). Approvers need
`APPROVE_QUOTATIONS`; nobody may approve their own quotation. Rejection requires a reason and returns
the quotation to `DRAFT`; it can be edited and resubmitted. Full history is kept.
