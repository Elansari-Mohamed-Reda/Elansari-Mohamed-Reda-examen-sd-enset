import { Component, OnInit, inject, signal } from '@angular/core';
import { JsonPipe } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { Beneficiary, DomainEventRecord } from '../../models/banking.models';
import { BeneficiaryService } from '../../services/beneficiary.service';

@Component({
  selector: 'app-beneficiary-details',
  imports: [RouterLink, JsonPipe],
  templateUrl: './beneficiary-details.html',
})
export class BeneficiaryDetails implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly beneficiaryService = inject(BeneficiaryService);

  readonly beneficiary = signal<Beneficiary | null>(null);
  readonly events = signal<DomainEventRecord[]>([]);
  readonly error = signal('');
  readonly loading = signal(true);

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id') || '';
    forkJoin({
      beneficiary: this.beneficiaryService.getById(id),
      events: this.beneficiaryService.getEvents(id),
    }).subscribe({
      next: ({ beneficiary, events }) => {
        this.beneficiary.set(beneficiary);
        this.events.set(events);
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(err?.error || 'Impossible de charger les détails du bénéficiaire.');
        this.loading.set(false);
      },
    });
  }
}
