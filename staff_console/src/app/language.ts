import { inject } from '@angular/core';
import { HttpInterceptorFn } from '@angular/common/http';
import { provideTranslateService, TranslateLoader, TranslateService } from '@ngx-translate/core';
import { of } from 'rxjs';
import de from './de-CH.json';
import en from './en.json';

export type Language = 'de-CH' | 'en';

export function preferredLanguage(): Language {
  return localStorage.getItem('fitnesslab.language') === 'en' ? 'en' : 'de-CH';
}

class BundledTranslations implements TranslateLoader {
  getTranslation(lang: string) {
    return of(lang === 'en' ? en : de);
  }
}

export function translations(lang: Language) {
  return provideTranslateService({
    lang,
    fallbackLang: 'de-CH',
    loader: { provide: TranslateLoader, useClass: BundledTranslations },
  });
}

export const languageHeader: HttpInterceptorFn = (request, next) => {
  if (!request.url.startsWith('/api/')) return next(request);
  const lang = inject(TranslateService).currentLang() ?? 'de-CH';
  return next(request.clone({ setHeaders: { 'Accept-Language': lang, 'ngsw-bypass': 'true' } }));
};
