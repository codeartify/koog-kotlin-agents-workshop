import { Component, ElementRef, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { seca } from './seca';

interface Member {
  id: string;
  name: string;
  age: number;
}
interface Item {
  id: string;
  kind: string;
  label: string;
  chf: number | null;
}
interface Guide {
  id: string;
  title: string;
  source: string;
  instruction: string;
}
interface Exercise {
  machine: string;
  sets: number;
  reps: number;
  session: string;
}
interface Plan {
  phases: { throughWeek: number; focus: string; exercises: Exercise[] }[];
  checkIns: number[];
  nutrition: string;
  sleep: string;
  tracking: string;
  movement: string;
  offers: string[];
  rationale: string;
  macros: { protein: number; carbs: number; fat: number; calories?: number };
}
interface Entry {
  id: number;
  review: { intake: ReturnType<typeof fresh>; plan: Plan };
}
function fresh() {
  const now = new Date();
  return {
    age: null as number | null,
    history: '',
    diet: '',
    recovery: '',
    experience: '',
    goals: '',
    notes: '',
    focus: 'maintain',
    days: 2,
    maintenance: null as number | null,
    commitment: 'assessment',
    support: 'none',
    running: false,
    selected: [] as string[],
    screened: false,
    reading: {
      date: new Date(now.getTime() - now.getTimezoneOffset() * 60000).toISOString().slice(0, 10),
      weight: null as number | null,
      waist: null as number | null,
      muscle: null as number | null,
      fat: null as number | null,
      visceral: null as number | null,
      gait: '',
      strength: [] as { machine: string; kg: number | null }[],
    },
  };
}

@Component({
  selector: 'app-transformation',
  imports: [FormsModule],
  templateUrl: './transformation.html',
  styleUrl: './transformation.css',
})
export class Transformation {
  private http = inject(HttpClient);
  base = '/api/transformations';
  busy = signal(false);
  error = signal('');
  members: Member[] = [];
  items: Item[] = [];
  guides: Guide[] = [];
  member = '';
  history: Entry[] = [];
  i = fresh();
  visits: ReturnType<typeof seca> = [];
  plan: Plan | null = null;
  trace: string[] = [];
  confirmed = false;
  cloud = false;
  version = 0;
  fields = [
    ['goals', 'Training goals'],
    ['experience', 'Training experience'],
    ['history', 'Conditions, injuries and surgery'],
    ['diet', 'Meals and nutrition habits'],
    ['recovery', 'Sleep, stress and recovery'],
    ['notes', 'Private trainer observations'],
  ] as const;
  readings = [
    ['weight', 'Weight · kg'],
    ['waist', 'Waist · cm'],
    ['muscle', 'Skeletal muscle · kg'],
    ['fat', 'Fat mass · kg'],
    ['visceral', 'Visceral fat · L'],
  ] as const;
  sections = [
    ['movement', 'Walking & running practice'],
    ['nutrition', 'Meals & habits'],
    ['tracking', 'Tracking progress'],
    ['sleep', 'Sleep & recovery'],
  ] as const;

  constructor() {
    this.run(async () => {
      const [people, catalog] = await Promise.all([
        firstValueFrom(this.http.get<Member[]>(this.base + '/members')),
        firstValueFrom(this.http.get<{ items: Item[]; guides: Guide[] }>(this.base + '/catalog')),
      ]);
      this.members = people;
      this.items = catalog.items;
      this.guides = catalog.guides;
    });
  }
  get url() {
    return this.base + '/' + encodeURIComponent(this.member);
  }
  get machines() {
    return this.items.filter((x) => ['EGYM', 'FLEXX'].includes(x.kind));
  }
  get egym() {
    return this.items.filter((x) => x.kind === 'EGYM');
  }
  get options() {
    return this.items.filter(
      (x) =>
        ['assessment', this.i.commitment, this.i.support].includes(x.id) ||
        (x.kind === 'RUN' && this.i.running),
    );
  }
  get credit() {
    const annual = this.items.find((o) => o.id === 'year')?.chf;
    const assessment = this.items.find((o) => o.id === 'assessment')?.chf;
    if (annual == null || assessment == null) return null;
    return { assessment, balance: annual - assessment };
  }
  get totals() {
    const m = this.plan!.macros;
    return 4 * (m.protein + m.carbs) + 9 * m.fat;
  }
  private host = inject<ElementRef<HTMLElement>>(ElementRef);

  private validFields() {
    this.error.set('');
    const invalid = this.host.nativeElement.querySelector<HTMLInputElement | HTMLTextAreaElement>(
      'input:invalid, textarea:invalid',
    );
    if (!invalid) return true;
    invalid.reportValidity();
    return false;
  }

  addReview() {
    const { phases, checkIns } = this.plan!;
    const last = phases.at(-1)?.throughWeek ?? 0;
    for (let week = Math.min(last, 52); week > 0; week--) {
      if (!checkIns.includes(week)) {
        checkIns.push(week);
        checkIns.sort((a, b) => a - b);
        this.changed();
        return;
      }
    }
    this.error.set(
      'No free review week. Check the last phase end week or edit an existing review.',
    );
  }

  async run(action: () => Promise<void>) {
    this.error.set('');
    this.busy.set(true);
    try {
      await action();
    } catch (e) {
      const code = e instanceof HttpErrorResponse ? e.status : 0;
      if (e instanceof HttpErrorResponse && code === 422 && Array.isArray(e.error?.issues)) {
        this.error.set(e.error.issues.join('\n'));
        return;
      }
      this.error.set(
        code === 503
          ? 'Koog is disabled. Choose the local template or configure Google in the workshop environment.'
          : code === 422
            ? 'Check screening, measurements, unique machines, weeks, macros and package choices.'
            : code === 400
              ? 'Complete all required fields and numeric values.'
              : 'Request failed or proposal could not be verified. Retry or use the local template.',
      );
    } finally {
      this.busy.set(false);
    }
  }
  choose(id: string) {
    this.member = id;
    this.history = [];
    this.reset();
    if (id)
      this.run(async () => {
        this.history = await firstValueFrom(this.http.get<Entry[]>(this.url + '/history'));
      });
  }
  reset() {
    this.i = fresh();
    this.i.age = this.members.find((m) => m.id === this.member)?.age ?? null;
    this.visits = [];
    this.cloud = false;
    this.plan = null;
    this.trace = [];
    this.changed();
  }
  open(entry: Entry, repeat = false) {
    this.reset();
    const { intake, plan } = structuredClone(entry.review);
    if (repeat) {
      const { age, reading } = this.i;
      reading.strength = intake.reading.strength.map((x) => ({ machine: x.machine, kg: null }));
      this.i = { ...intake, age, reading, screened: false };
    } else {
      this.i = intake;
      this.plan = plan;
      this.version = entry.id;
    }
  }
  changed() {
    this.error.set('');
    this.confirmed = false;
    this.version = 0;
  }
  async upload(file: HTMLInputElement) {
    const csv = file.files?.[0];
    file.value = '';
    this.visits = [];
    this.error.set('');
    if (!csv) return;
    this.busy.set(true);
    try {
      if (csv.size > 2000000) throw Error();
      this.visits = seca(await csv.text());
      if (!this.visits.length) throw Error();
    } catch {
      this.error.set('Use a German seca TableView CSV with dated weight values (up to 2 MB).');
    } finally {
      this.busy.set(false);
    }
  }
  importVisit(index: string) {
    if (!index) return;
    const { label, ...values } = this.visits[Number(index)];
    Object.assign(this.i.reading, values, { waist: null });
  }
  toggle(ids: string[], id: string) {
    if (ids.includes(id)) ids.splice(ids.indexOf(id), 1);
    else ids.push(id);
  }
  addStrength() {
    const next = this.egym.find((m) => !this.i.reading.strength.some((s) => s.machine === m.id));
    if (next) this.i.reading.strength.push({ machine: next.id, kg: null });
  }
  draft() {
    if (!this.validFields()) return;
    this.run(async () => {
      const result = await firstValueFrom(
        this.http.post<{ plan: Plan; trace: string[] }>(this.url + '/draft', {
          intake: this.i,
          useAgent: this.cloud,
        }),
      );
      this.plan = result.plan;
      this.trace = result.trace;
      this.changed();
    });
  }
  save() {
    if (!this.validFields()) return;
    this.run(async () => {
      const review = structuredClone({
        intake: this.i,
        plan: this.plan!,
        confirmed: this.confirmed,
      });
      const id = await firstValueFrom(this.http.post<number>(this.url + '/reviews', review));
      this.version = id;
      this.history.unshift({ id, review });
    });
  }
}
