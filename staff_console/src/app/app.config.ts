import { isDevMode } from '@angular/core';
import { provideServiceWorker } from '@angular/service-worker';
import { preferredLanguage, translations, languageHeader } from './language';
import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideHttpClient, withInterceptors } from '@angular/common/http';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideServiceWorker('ngsw-worker.js', {
      enabled: !isDevMode(),
      registrationStrategy: 'registerImmediately',
    }),
    translations(preferredLanguage()),
    provideHttpClient(withInterceptors([languageHeader])),
  ],
};
