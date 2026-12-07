import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import type { Catalog } from '../api/types';
import { ApplicationForm } from './ApplicationForm';

const catalog: Catalog = {
  currencies: ['EUR', 'USD'],
  categories: [
    { code: 'IT', name: 'IT Equipment', costCenters: [{ code: 'IT-100', name: 'Workplace IT' }] },
    {
      code: 'SOFTWARE',
      name: 'Software',
      costCenters: [
        { code: 'SW-100', name: 'Licenses' },
        { code: 'SW-200', name: 'Cloud Services' },
      ],
    },
  ],
};

describe('ApplicationForm', () => {
  it('offers only the cost centers of the selected category and resets the choice when the category changes', async () => {
    const user = userEvent.setup();
    render(<ApplicationForm catalog={catalog} onSubmit={vi.fn()} />);
    const costCenter = screen.getByLabelText('Cost center');
    expect(costCenter).toBeDisabled();

    await user.selectOptions(screen.getByLabelText('Category'), 'Software');
    const options = within(costCenter).getAllByRole('option').map((o) => o.textContent);
    expect(options).toEqual(['Select…', 'SW-100 – Licenses', 'SW-200 – Cloud Services']);

    await user.selectOptions(costCenter, 'SW-200');
    await user.selectOptions(screen.getByLabelText('Category'), 'IT Equipment');
    expect(costCenter).toHaveValue('');
  });

  it('previews the number of required approvals as the amount is typed', async () => {
    const user = userEvent.setup();
    render(<ApplicationForm catalog={catalog} onSubmit={vi.fn()} />);

    await user.type(screen.getByLabelText('Amount'), '2500');
    expect(screen.getByRole('status')).toHaveTextContent('3 approvals required');
  });

  it('blocks submission and shows errors when required fields are missing', async () => {
    const user = userEvent.setup();
    const onSubmit = vi.fn();
    render(<ApplicationForm catalog={catalog} onSubmit={onSubmit} />);

    await user.click(screen.getByRole('button', { name: 'Submit application' }));

    expect(onSubmit).not.toHaveBeenCalled();
    expect(screen.getByText('Title is required')).toBeInTheDocument();
    expect(screen.getByText('Choose a cost center')).toBeInTheDocument();
  });

  it('submits a typed request', async () => {
    const user = userEvent.setup();
    const onSubmit = vi.fn();
    render(<ApplicationForm catalog={catalog} onSubmit={onSubmit} />);

    await user.type(screen.getByLabelText('Title'), '  CAD licenses ');
    await user.type(screen.getByLabelText('Description'), 'For the design team');
    await user.type(screen.getByLabelText('Amount'), '1200.50');
    await user.selectOptions(screen.getByLabelText('Currency'), 'USD');
    await user.selectOptions(screen.getByLabelText('Category'), 'Software');
    await user.selectOptions(screen.getByLabelText('Cost center'), 'SW-100');
    await user.click(screen.getByRole('button', { name: 'Submit application' }));

    expect(onSubmit).toHaveBeenCalledWith({
      title: 'CAD licenses',
      description: 'For the design team',
      amount: 1200.5,
      currency: 'USD',
      categoryCode: 'SOFTWARE',
      costCenterCode: 'SW-100',
    });
  });

  it('shows field errors returned by the server', () => {
    render(
      <ApplicationForm
        catalog={catalog}
        onSubmit={vi.fn()}
        serverErrors={{ costCenterCode: 'Cost center SW-100 does not belong to category IT' }}
      />,
    );
    expect(screen.getByText('Cost center SW-100 does not belong to category IT')).toBeInTheDocument();
  });
});
