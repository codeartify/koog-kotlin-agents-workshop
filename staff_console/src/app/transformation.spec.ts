import { translations } from './language';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { within } from '@testing-library/dom';
import userEvent from '@testing-library/user-event';
import { describe, it, expect } from 'vitest';
import { Transformation } from './transformation';

const members = [
  { id: 'alex', name: 'Alex Test', age: 34 },
  { id: 'sam', name: 'Sam Test', age: 45 },
];

async function trainerConsole() {
  TestBed.configureTestingModule({
    imports: [Transformation],
    providers: [translations('en'), provideHttpClient(), provideHttpClientTesting()],
  });
  const fixture = TestBed.createComponent(Transformation);
  const screen = within(fixture.nativeElement);
  const user = userEvent.setup();
  const api = TestBed.inject(HttpTestingController);
  const root = '/api/transformations';
  api.expectOne(root + '/members').flush(members);
  api.expectOne(root + '/catalog').flush({
    items: [
      { id: 'hip', kind: 'FLEXX', label: 'Hip stretch' },
      { id: 'row', kind: 'EGYM', label: 'Seated row' },
    ],
    guides: [],
  });
  await fixture.whenStable();

  async function selectCustomer(id: string, history: unknown[] = []) {
    await user.selectOptions(screen.getByRole('combobox', { name: /Customer/ }), id);
    api.expectOne(root + '/' + id + '/history').flush(history);
    await fixture.whenStable();
  }
  return { screen, user, selectCustomer };
}

describe('Trainer assessments', () => {
  it('clears private assessment notes when switching customers', async () => {
    const { screen, user, selectCustomer } = await trainerConsole();
    await selectCustomer('alex');
    await user.type(screen.getByLabelText(/Private trainer observations/), 'Private note for Alex');
    await selectCustomer('sam');
    expect(screen.getByLabelText<HTMLTextAreaElement>(/Private trainer observations/).value).toBe(
      '',
    );
  });

  it('offers only strength equipment for maximum testing', async () => {
    const { screen, user, selectCustomer } = await trainerConsole();
    await selectCustomer('alex');
    await user.click(screen.getByText(/EGYM maximum strength/));
    await user.click(screen.getByRole('button', { name: /Add machine/ }));
    const choices = within(screen.getByRole('combobox', { name: /Strength machine/ }));
    expect(choices.getByRole('option', { name: 'Seated row' })).toBeTruthy();
    expect(choices.queryByRole('option', { name: 'Hip stretch' })).toBeNull();
  });

  it('keeps the previous Hub test name but requires a fresh result at a check-in', async () => {
    const { screen, user, selectCustomer } = await trainerConsole();
    const reading = {
      date: '2025-05-15',
      weight: 80,
      strength: [],
      flexibility: [{ area: 'Left shoulder', result: '75°' }],
    };
    await selectCustomer('alex', [{ id: 1, review: { intake: { reading, selected: [] } } }]);
    await user.click(screen.getByText(/latest saved/));
    await user.click(screen.getByRole('button', { name: 'New check-in' }));
    await user.click(screen.getByText(/EGYM Hub flexibility/));
    expect(screen.getByLabelText<HTMLInputElement>('Test and side').value).toBe('Left shoulder');
    expect(screen.getByLabelText<HTMLInputElement>('Hub result').value).toBe('');
  });

  it('shows a recoverable import error without clearing manual measurements', async () => {
    const { screen, user, selectCustomer } = await trainerConsole();
    await selectCustomer('alex');
    await user.click(screen.getByText(/seca measurements/));
    const weight = screen.getByLabelText<HTMLInputElement>(/Weight · kg/);
    await user.type(weight, '82');
    const invalid = new File(['invalid CSV'], 'bad.csv', { type: 'text/csv' });
    await user.upload(screen.getByLabelText(/seca TableView/), invalid);
    expect((await screen.findByRole('alert')).textContent).toMatch(/CSV/i);
    expect(weight.valueAsNumber).toBe(82);
  });
});
