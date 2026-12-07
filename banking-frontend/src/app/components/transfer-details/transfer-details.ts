import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe, JsonPipe } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { forkJoin, retry } from 'rxjs';
import { DomainEventRecord, Transfer, TransferStatus } from '../../models/banking.models';
import { AuthStateService } from '../../services/auth-state.service';
import { TransferService } from '../../services/transfer.service';

@Component({
  selector: 'app-transfer-details',
  imports: [RouterLink, DatePipe, DecimalPipe, JsonPipe],
  templateUrl: './transfer-details.html',
})
export class TransferDetails implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly transferService = inject(TransferService);
  readonly auth = inject(AuthStateService);

  readonly transfer = signal<Transfer | null>(null);
  readonly events = signal<DomainEventRecord[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly success = signal('');

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    const id = this.route.snapshot.paramMap.get('id') || '';
    this.loading.set(true);
    forkJoin({
      transfer: this.transferService.getById(id).pipe(retry({ count: 4, delay: 250 })),
      events: this.transferService.getEvents(id).pipe(retry({ count: 4, delay: 250 })),
    }).subscribe({
      next: ({ transfer, events }) => {
        this.transfer.set(transfer);
        this.events.set(events);
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(err?.error || 'Impossible de charger les détails du virement.');
        this.loading.set(false);
      },
    });
  }

  transition(newStatus: TransferStatus): void {
    const current = this.transfer();
    if (!current) return;
    const reason = prompt(`Motif du passage à ${newStatus} :`, `Transition vers ${newStatus}`);
    if (reason === null) return;
    this.error.set('');
    this.success.set('');
    this.transferService.changeStatus({ transferId: current.id, newStatus, reason }).subscribe({
      next: () => {
        this.success.set(`Statut mis à jour vers ${newStatus}.`);
        setTimeout(() => this.load(), 350);
      },
      error: (err) => {
        this.error.set(err?.error || 'Transition refusée.');
      },
    });
  }
}
