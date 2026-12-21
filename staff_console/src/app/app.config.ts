import { preferredLanguage, translations, languageHeader } from './language';
import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideHttpClient, withInterceptors } from '@angular/common/http';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    translations(preferredLanguage()),
    provideHttpClient(withInterceptors([languageHeader])),
  ],
};
