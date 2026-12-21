import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { Component, ElementRef, inject, signal } from '@angular/core';
import { JsonPipe } from '@angular/common';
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
interface Suggestion {
  action: 'ADD' | 'REMOVE';
  machine: string;
  reason: string;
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
interface Preview {
  token: string;
  notice: string;
  available: boolean;
  disclosure: {
    brief: {
      goal: string;
      daysPerWeek: number;
      selected: string[];
      commitment: string;
      support: string;
      running: boolean;
      topics: string[];
    };
    equipment: Item[];
    offers: Item[];
    guides: Guide[];
  };
}
function newScreening() {
  return {
    interested: false,
    suitabilityChecked: false,
    repeatedEfforts: false,
    foodProtein: null as number | null,
    dairySuitable: false,
    selected: [] as string[],
    includeInPdf: false,
  };
}
interface SupplementOption {
  product: Item;
  reason: string;
}
interface Entry {
  id: number;
  review: {
    intake: ReturnType<typeof fresh>;
    plan: Plan;
    supplements?: ReturnType<typeof newScreening>;
    language?: string;
  };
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
      flexibility: [] as { area: string; result: string }[],
      strength: [] as { machine: string; kg: number | null }[],
    },
  };
}

@Component({
  selector: 'app-transformation',
  imports: [TranslatePipe, FormsModule, JsonPipe],
  templateUrl: './transformation.html',
  styleUrl: './transformation.css',
})
export class Transformation {
  readonly locale = inject(TranslateService);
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
  suggestions: Suggestion[] = [];
  stationGroups = [
    { kind: 'FLEXX', label: 'fle-xx' },
    { kind: 'EGYM', label: 'EGYM' },
  ];
  machineLabel(id: string) {
    return (
      this.machines.find((m) => m.id === id)?.label ?? this.locale.instant('unavailableMachine')
    );
  }
  goTo(panel: HTMLDetailsElement) {
    panel.open = true;
    panel.querySelector('summary')?.focus({ preventScroll: true });
    panel.scrollIntoView({ block: 'start' });
  }
  decide(suggestion: Suggestion, apply: boolean) {
    const plan = this.plan;
    if (!plan || !this.suggestions.includes(suggestion)) return;
    if (apply) {
      const machine = suggestion.machine;
      const station = this.machines.find((m) => m.id === machine);
      if (!station) return;
      if (suggestion.action === 'ADD') {
        if (
          plan.phases.some(
            (p) => p.exercises.length >= 24 && !p.exercises.some((e) => e.machine === machine),
          )
        ) {
          this.error.set(this.locale.instant('makeRoomBeforeAddingAMachine'));
          return;
        }
        if (!this.i.selected.includes(machine)) this.i.selected.push(machine);
        plan.phases.forEach((p, index) => {
          if (!p.exercises.some((e) => e.machine === machine)) {
            const level = Math.min(index, 2);
            const mobility = station.kind === 'FLEXX';
            p.exercises.push({
              machine,
              session: 'A',
              sets: mobility ? 1 : level + 1,
              reps: mobility ? 5 : 12 - 2 * level,
            });
          }
        });
      } else {
        this.i.selected = this.i.selected.filter((id) => id !== machine);
        for (const phase of plan.phases)
          phase.exercises = phase.exercises.filter((e) => e.machine !== machine);
      }
    }
    this.suggestions = this.suggestions.filter((s) => s !== suggestion);
    this.changed();
  }
  supplements = newScreening();
  supplementOptions: SupplementOption[] | null = null;

  clearProducts() {
    this.supplementOptions = null;
    this.supplements.selected = [];
    this.supplements.includeInPdf = false;
  }

  resetScreening() {
    this.supplements = newScreening();
    this.supplementOptions = null;
  }

  suggestProducts() {
    if (!this.plan || !this.supplements.interested || !this.supplements.suitabilityChecked) return;
    const proteinTarget = this.plan.macros.protein;
    this.run(async () => {
      this.supplementOptions = await firstValueFrom(
        this.http.post<SupplementOption[]>(this.base + '/supplements', {
          review: this.supplements,
          proteinTarget,
        }),
      );
    });
  }

  chooseProduct(id: string) {
    this.toggle(this.supplements.selected, id);
    this.supplements.includeInPdf = false;
  }

  confirmed = false;
  preview: Preview | null = null;
  customerAgreed = false;
  topics: string[] = [];
  coachingTopics = [
    ['BEGINNER', 'beginner'],
    ['EXPERIENCED', 'experienced'],
    ['MOBILITY', 'mobility'],
    ['WALKING_TECHNIQUE', 'walkingTechnique'],
    ['MEAL_ROUTINE', 'regularMeals'],
    ['SLEEP_ROUTINE', 'sleepRoutine'],
  ];

  describeChoices(ids: string[]) {
    return (
      ids
        .map(
          (id) =>
            this.coachingTopics
              .filter((t) => t[0] === id)
              .map((t) => this.locale.instant(t[1]))[0] ??
            this.items.find((item) => item.id === id)?.label ??
            id,
        )
        .join(', ') || this.locale.instant('none')
    );
  }
  goals: Record<string, string> = {
    maintain: 'maintain',
    gain: 'gainMuscle',
    fat: 'loseFat',
    both: 'loseFatAndGainMuscle',
  };

  closePreview() {
    this.preview = null;
    this.customerAgreed = false;
  }

  reviewSharing() {
    if (!this.validFields()) return;
    this.run(async () => {
      this.preview = await firstValueFrom(
        this.http.post<Preview>(this.url + '/preview', {
          intake: this.i,
          topics: this.topics,
        }),
      );
      this.host.nativeElement.scrollIntoView({ block: 'start' });
    });
  }
  version = 0;
  fields = [
    ['goals', 'trainingGoals'],
    ['experience', 'trainingExperience'],
    ['history', 'conditionsInjuriesAndSurgery'],
    ['diet', 'mealsAndNutritionHabits'],
    ['recovery', 'sleepStressAndRecovery'],
    ['notes', 'privateTrainerObservations'],
  ] as const;
  readings = [
    ['weight', 'weightKg'],
    ['waist', 'waistCm'],
    ['muscle', 'skeletalMuscleKg'],
    ['fat', 'fatMassKg'],
    ['visceral', 'visceralFatL'],
  ] as const;
  sections = [
    ['movement', 'walkingRunningPractice'],
    ['nutrition', 'mealsHabits'],
    ['tracking', 'trackingProgress'],
    ['sleep', 'sleepRecovery'],
  ] as const;

  planLanguage = 'de-CH';

  displayDate(date: string) {
    return this.locale.currentLang() === 'de-CH' && date
      ? date.split('-').reverse().join('.')
      : date;
  }

  languageChanged() {
    this.closePreview();
    this.confirmed = false;
    this.run(async () => {
      const catalog = await firstValueFrom(
        this.http.get<{ items: Item[]; guides: Guide[] }>(this.base + '/catalog'),
      );
      this.items = catalog.items;
      this.guides = catalog.guides;
    }).then(() => {
      if (this.supplementOptions) this.suggestProducts();
    });
  }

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
    for (let parent = invalid.parentElement; parent; parent = parent.parentElement) {
      if (parent instanceof HTMLDetailsElement) parent.open = true;
    }
    invalid.focus();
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
    this.error.set(this.locale.instant('noFreeReviewWeekCheckThe'));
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
        code === 502
          ? this.locale.instant('wrongLanguage')
          : code === 503
            ? this.locale.instant('aiPlanningIsUnavailableChooseA')
            : code === 422
              ? this.locale.instant('checkScreeningMeasurementsUniqueMachinesWeeks')
              : code === 400
                ? this.locale.instant('completeAllRequiredFieldsAndNumeric')
                : this.locale.instant('requestFailedOrProposalCouldNot'),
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
    this.resetScreening();
    this.i = fresh();
    this.i.age = this.members.find((m) => m.id === this.member)?.age ?? null;
    this.visits = [];
    this.closePreview();
    this.topics = [];
    this.plan = null;
    this.suggestions = [];
    this.changed();
    this.host.nativeElement
      .querySelectorAll('details')
      .forEach((panel) => (panel.open = panel.id === 'intake'));
  }
  open(entry: Entry, repeat = false) {
    this.reset();
    const { intake, plan } = structuredClone(entry.review);
    if (repeat) {
      const { age, reading } = this.i;
      reading.flexibility = intake.reading.flexibility.map((t) => ({ area: t.area, result: '' }));
      reading.strength = intake.reading.strength.map((x) => ({ machine: x.machine, kg: null }));
      this.i = { ...intake, age, reading, screened: false };
    } else {
      this.i = intake;
      this.plan = plan;
      this.planLanguage = entry.review.language ?? 'en';
      this.version = entry.id;
      this.supplements = structuredClone(entry.review.supplements ?? newScreening());
      if (this.supplements.selected.length) this.suggestProducts();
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
      this.error.set(this.locale.instant('useAGermanSecaTableviewCsv'));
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
  draft(useAgent = false) {
    if (useAgent && (!this.preview?.available || !this.customerAgreed)) return;
    if (!this.validFields()) return;
    const permission = useAgent
      ? { token: this.preview!.token, customerAgreed: this.customerAgreed }
      : null;
    this.closePreview();
    this.run(async () => {
      const result = await firstValueFrom(
        this.http.post<{ plan: Plan; suggestions: Suggestion[] }>(this.url + '/draft', {
          intake: this.i,
          useAgent,
          topics: useAgent ? this.topics : [],
          permission,
        }),
      );
      this.resetScreening();
      this.planLanguage = this.locale.currentLang() ?? 'de-CH';
      this.plan = result.plan;
      this.suggestions = result.suggestions;
      this.host.nativeElement.scrollIntoView({ block: 'start' });
      this.changed();
    });
  }
  save() {
    if (this.suggestions.length || !this.confirmed || !this.validFields()) return;
    this.run(async () => {
      const review = structuredClone({
        intake: this.i,
        plan: this.plan!,
        confirmed: this.confirmed,
        language: this.planLanguage,
        supplements: this.supplements,
      });
      const id = await firstValueFrom(this.http.post<number>(this.url + '/reviews', review));
      this.version = id;
      this.history.unshift({ id, review });
    });
  }
}
