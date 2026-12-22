import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { Transformation } from './transformation';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

type MembershipAction = 'PAUSE' | 'RESUME' | 'REACTIVATE' | 'CANCEL';

interface ToolCallTrace {
  tool: string;
  result: string;
}

interface MembershipCaseAssessment {
  membershipId: string | null;
  currentStatus: 'ACTIVE' | 'PAUSED' | 'SUSPENDED' | 'CANCELLED' | null;
  summary: string;
  relevantEvidence: string[];
  possibleActions: MembershipAction[];
  proposedAction: MembershipAction | null;
  requiresHumanConfirmation: boolean;
  warnings: string[];
}

interface StaffAssistantResponse {
  conversationId: string;
  assessment: MembershipCaseAssessment;
  trace: ToolCallTrace[];
}

interface ConversationMessage {
  author: 'staff' | 'assistant';
  text: string;
}

@Component({
  selector: 'staff-console',
  host: {
    '(window:appinstalled)': 'installed.set(true)',
    '(window:beforeinstallprompt)': 'offerInstall($event)',
  },
  imports: [TranslatePipe, Transformation],
  templateUrl: './app.html',
  styleUrl: './app.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class App {
  protected readonly installed = signal(
    window.matchMedia('(display-mode: standalone)').matches ||
      !!(navigator as Navigator & { standalone?: boolean }).standalone,
  );
  protected readonly installPrompt = signal<(Event & { prompt(): Promise<unknown> }) | null>(null);

  protected offerInstall(event: Event) {
    if (!('prompt' in event) || typeof event.prompt !== 'function') return;
    event.preventDefault();
    this.installPrompt.set(event as Event & { prompt(): Promise<unknown> });
  }

  protected async install(help: HTMLDialogElement) {
    const prompt = this.installPrompt();
    if (!prompt) return;
    this.installPrompt.set(null);
    try {
      await prompt.prompt();
      help.close();
    } catch {
      // Keep the platform instructions available if the browser declined the prompt.
    }
  }

  protected readonly planning = signal(true);
  readonly locale = inject(TranslateService);
  private readonly http = inject(HttpClient);
  private readonly conversationId = crypto.randomUUID();

  protected readonly prompt = signal('');
  protected readonly pending = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly messages = signal<ConversationMessage[]>([]);
  protected readonly result = signal<StaffAssistantResponse | null>(null);

  protected readonly examples = [
    'whatIsTheCurrentStatusOf',
    'whatHappenedToThisMembershipAnd',
    'checkWhetherAnOpenInvoiceExplains',
  ];

  constructor() {
    this.updateDocument(this.locale.currentLang() ?? 'de-CH');
  }

  private updateDocument(lang: string) {
    document.documentElement.lang = lang;
    document.title = lang === 'en' ? 'FitnessLab | Staff console' : 'FitnessLab | Trainerbereich';
  }

  setLanguage(lang: 'de-CH' | 'en', trainer: Transformation) {
    localStorage.setItem('fitnesslab.language', lang);
    this.locale.use(lang);
    this.updateDocument(lang);
    this.error.set(null);
    trainer.languageChanged();
  }

  protected useExample(example: string): void {
    this.prompt.set(example);
  }

  protected async send(): Promise<void> {
    const message = this.prompt().trim();
    if (!message || this.pending()) return;

    this.pending.set(true);
    this.error.set(null);
    this.prompt.set('');
    this.messages.update((messages) => [...messages, { author: 'staff', text: message }]);

    try {
      const response = await firstValueFrom(
        this.http.post<StaffAssistantResponse>(
          `/api/staff-assistant/conversations/${this.conversationId}/messages`,
          { message },
        ),
      );
      this.result.set(response);
      this.messages.update((messages) => [
        ...messages,
        { author: 'assistant', text: response.assessment.summary },
      ]);
    } catch (error) {
      this.error.set(this.describeError(error));
    } finally {
      this.pending.set(false);
    }
  }

  private describeError(error: unknown): string {
    if (error instanceof HttpErrorResponse && error.status === 503) {
      return this.locale.instant('theAssistantIsUnavailableAskYour');
    }
    return this.locale.instant('theAssistantCouldNotCompleteThis');
  }
}
