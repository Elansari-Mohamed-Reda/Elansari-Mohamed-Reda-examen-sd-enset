import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Transfer, TransferStatus } from '../../models/banking.models';
import { AuthStateService } from '../../services/auth-state.service';
import { TransferService } from '../../services/transfer.service';

@Component({
  selector: 'app-transfers',
  imports: [RouterLink, FormsModule, DatePipe, DecimalPipe],
  templateUrl: './transfers.html',
})
export class Transfers implements OnInit {
  private readonly transferService = inject(TransferService);
  readonly auth = inject(AuthStateService);

  readonly transfers = signal<Transfer[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly success = signal('');
  statusFilter: TransferStatus | '' = '';

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set('');
    this.transferService.getAll(this.statusFilter).subscribe({
      next: (data) => {
        this.transfers.set(data);
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(err?.error || 'Erreur lors du chargement des virements.');
        this.loading.set(false);
      },
    });
  }

  updateStatus(transfer: Transfer, newStatus: TransferStatus): void {
    const reason = prompt(`Motif du passage à ${newStatus} :`, `Transition vers ${newStatus}`);
    if (reason === null) return;
    this.error.set('');
    this.success.set('');
    this.transferService.changeStatus({ transferId: transfer.id, newStatus, reason }).subscribe({
      next: () => {
        this.success.set(`Statut du virement mis à jour vers ${newStatus}.`);
        setTimeout(() => this.load(), 350);
      },
      error: (err) => {
        this.error.set(err?.error || 'Transition de statut refusée.');
      },
    });
  }

  statusBadgeClass(status: string): string {
    switch (status) {
      case 'EXECUTED':
        return 'bg-success-subtle text-success';
      case 'PENDING':
        return 'bg-warning-subtle text-warning-emphasis';
      case 'REJECTED':
        return 'bg-danger-subtle text-danger';
      case 'CANCELED':
        return 'bg-secondary-subtle text-secondary';
      default:
        return 'bg-light text-dark';
    }
  }
}
