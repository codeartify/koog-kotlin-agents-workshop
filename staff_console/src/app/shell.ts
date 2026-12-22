import { ChangeDetectionStrategy, Component, signal } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { App } from './app';

@Component({
  selector: 'app-root',
  imports: [App, TranslatePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    '(window:online)': 'reconnect()',
    '(window:offline)': 'online.set(false)',
  },
  template: `
    @if (started()) {
      <staff-console [hidden]="!online()" />
    }
    @if (!online()) {
      <main role="status">
        <img src="fitnesslab.svg" width="190" alt="FitnessLab" />
        <h1>{{ 'offlineTitle' | translate }}</h1>
        <p>{{ 'offlineInstructions' | translate }}</p>
        @if (started()) {
          <p>{{ 'offlineDraft' | translate }}</p>
        }
      </main>
    }
  `,
  styles: `
    main {
      max-width: 26rem;
      margin: auto;
      padding: 22dvh 24px 24px;
      line-height: 1.55;
    }
    h1 {
      color: var(--lime);
    }
    staff-console[hidden] {
      display: none;
    }
  `,
})
export class Shell {
  protected readonly online = signal(navigator.onLine);
  // Mount once. Losing Wi-Fi must never destroy the current assessment.
  protected readonly started = signal(this.online());

  protected reconnect() {
    this.online.set(true);
    this.started.set(true);
  }
}
