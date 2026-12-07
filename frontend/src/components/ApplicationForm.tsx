import { useState, type FormEvent, type ReactNode } from 'react';
import type { Catalog, CreateApplicationRequest } from '../api/types';
import { requiredApprovals } from '../lib/approvals';

interface Props {
  catalog: Catalog;
  onSubmit: (request: CreateApplicationRequest) => void;
  submitting?: boolean;
  /** Field errors from the server, keyed by field name. */
  serverErrors?: Record<string, string>;
}

interface FormState {
  title: string;
  description: string;
  amount: string;
  currency: string;
  categoryCode: string;
  costCenterCode: string;
}

/**
 * The "new IA" form. It has no data fetching of its own, which makes it easy to test.
 * Client-side checks are for convenience only. The backend validates everything again.
 */
export function ApplicationForm({ catalog, onSubmit, submitting = false, serverErrors = {} }: Props) {
  const [form, setForm] = useState<FormState>({
    title: '',
    description: '',
    amount: '',
    currency: catalog.currencies[0] ?? '',
    categoryCode: '',
    costCenterCode: '',
  });
  const [errors, setErrors] = useState<Record<string, string>>({});

  const costCenters = catalog.categories.find((c) => c.code === form.categoryCode)?.costCenters ?? [];
  const approvals = requiredApprovals(Number(form.amount));
  const allErrors = { ...serverErrors, ...errors };

  function update<K extends keyof FormState>(field: K, value: FormState[K]) {
    setForm((current) => ({
      ...current,
      [field]: value,
      // A cost center only makes sense inside its category, so changing the category resets it.
      ...(field === 'categoryCode' ? { costCenterCode: '' } : {}),
    }));
    setErrors((current) => ({ ...current, [field]: '' }));
  }

  function validate(): Record<string, string> {
    const found: Record<string, string> = {};
    if (!form.title.trim()) found.title = 'Title is required';
    if (!form.description.trim()) found.description = 'Description is required';
    const amount = Number(form.amount);
    if (!form.amount || !Number.isFinite(amount) || amount < 0.01) found.amount = 'Enter an amount of at least 0.01';
    else if (!/^\d+(\.\d{1,2})?$/.test(form.amount)) found.amount = 'Use at most 2 decimals';
    if (!form.categoryCode) found.categoryCode = 'Choose a category';
    if (!form.costCenterCode) found.costCenterCode = 'Choose a cost center';
    return found;
  }

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    const found = validate();
    setErrors(found);
    if (Object.values(found).some(Boolean)) return;
    onSubmit({
      title: form.title.trim(),
      description: form.description.trim(),
      amount: Number(form.amount),
      currency: form.currency,
      categoryCode: form.categoryCode,
      costCenterCode: form.costCenterCode,
    });
  }

  return (
    <form className="form" onSubmit={handleSubmit} noValidate>
      <Field label="Title" htmlFor="title" error={allErrors.title}>
        <input id="title" maxLength={200} value={form.title} onChange={(e) => update('title', e.target.value)} />
      </Field>

      <Field label="Description" htmlFor="description" error={allErrors.description}>
        <textarea
          id="description"
          rows={4}
          maxLength={4000}
          value={form.description}
          onChange={(e) => update('description', e.target.value)}
        />
      </Field>

      <div className="form-row">
        <Field label="Amount" htmlFor="amount" error={allErrors.amount}>
          <input
            id="amount"
            inputMode="decimal"
            placeholder="0.00"
            value={form.amount}
            onChange={(e) => update('amount', e.target.value.trim())}
          />
        </Field>
        <Field label="Currency" htmlFor="currency" error={allErrors.currency}>
          <select id="currency" value={form.currency} onChange={(e) => update('currency', e.target.value)}>
            {catalog.currencies.map((code) => (
              <option key={code}>{code}</option>
            ))}
          </select>
        </Field>
      </div>

      <p className="hint" role="status">
        {approvals === null
          ? 'One approval is required for every started 1,000.'
          : `${approvals} approval${approvals === 1 ? '' : 's'} required`}
      </p>

      <div className="form-row">
        <Field label="Category" htmlFor="category" error={allErrors.categoryCode}>
          <select id="category" value={form.categoryCode} onChange={(e) => update('categoryCode', e.target.value)}>
            <option value="">Select…</option>
            {catalog.categories.map((category) => (
              <option key={category.code} value={category.code}>
                {category.name}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Cost center" htmlFor="costCenter" error={allErrors.costCenterCode}>
          <select
            id="costCenter"
            value={form.costCenterCode}
            disabled={!form.categoryCode}
            onChange={(e) => update('costCenterCode', e.target.value)}
          >
            <option value="">{form.categoryCode ? 'Select…' : 'Choose a category first'}</option>
            {costCenters.map((costCenter) => (
              <option key={costCenter.code} value={costCenter.code}>
                {costCenter.code} – {costCenter.name}
              </option>
            ))}
          </select>
        </Field>
      </div>

      <div className="form-actions">
        <button type="submit" className="button button-primary" disabled={submitting}>
          {submitting ? 'Submitting…' : 'Submit application'}
        </button>
      </div>
    </form>
  );
}

function Field({
  label,
  htmlFor,
  error,
  children,
}: {
  label: string;
  htmlFor: string;
  error?: string;
  children: ReactNode;
}) {
  return (
    <div className={`field${error ? ' field-invalid' : ''}`}>
      <label htmlFor={htmlFor}>{label}</label>
      {children}
      {error && <span className="field-error">{error}</span>}
    </div>
  );
}
