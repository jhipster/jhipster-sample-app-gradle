import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';

import { Account, AccountService } from 'app/core/auth';
import { TranslateDirective } from 'app/shared/language';

import { Session } from './session.model';
import { SessionsService } from './sessions.service';

@Component({
  selector: 'jhi-sessions',
  imports: [DatePipe, TranslateDirective],
  templateUrl: './sessions.html',
})
export default class Sessions implements OnInit {
  readonly account = signal<Account | null>(null);
  readonly error = signal(false);
  readonly success = signal(false);
  readonly sessions = signal<Session[]>([]);

  private readonly sessionsService = inject(SessionsService);
  private readonly accountService = inject(AccountService);

  ngOnInit(): void {
    this.sessionsService.findAll().subscribe(sessions => this.sessions.set(sessions));

    this.accountService.identity().subscribe(account => this.account.set(account));
  }

  invalidate(series: string): void {
    this.error.set(false);
    this.success.set(false);

    this.sessionsService.delete(encodeURIComponent(series)).subscribe({
      next: () => {
        this.success.set(true);
        this.sessionsService.findAll().subscribe(sessions => this.sessions.set(sessions));
      },
      error: () => this.error.set(true),
    });
  }
}
