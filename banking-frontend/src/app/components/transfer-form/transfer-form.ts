import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Beneficiary, TransferType } from '../../models/banking.models';
import { BeneficiaryService } from '../../services/beneficiary.service';
import { TransferService } from '../../services/transfer.service';

@Component({
  selector: 'app-transfer-form',
  imports: [FormsModule, RouterLink],
  templateUrl: './transfer-form.html',
})
export class TransferForm implements OnInit {
  private readonly beneficiaryService = inject(BeneficiaryService);
  private readonly transferService = inject(TransferService);
  private readonly router = inject(Router);

  readonly beneficiaries = signal<Beneficiary[]>([]);
  readonly saving = signal(false);
  readonly error = signal('');

  beneficiaryId = '';
  ribCompteDebite = '011780000012345678901234';
  montant = 250;
  description = '';
  type: TransferType = 'NORMAL';

  ngOnInit(): void {
    this.beneficiaryService.getAll().subscribe({
      next: (data) => {
        this.beneficiaries.set(data);
        if (data.length > 0) {
          this.beneficiaryId = data[0].id;
        }
      },
      error: () => {
        this.error.set('Impossible de charger la liste des bénéficiaires.');
      },
    });
  }

  setSourceRib(rib: string): void {
    this.ribCompteDebite = rib;
  }

  submit(): void {
    this.error.set('');
    this.saving.set(true);
    this.transferService
      .create({
        beneficiaryId: this.beneficiaryId,
        ribCompteDebite: this.ribCompteDebite,
        montant: Number(this.montant),
        description: this.description,
        type: this.type,
      })
      .subscribe({
        next: (id) => {
          this.saving.set(false);
          this.router.navigate(['/transfers', id]);
        },
        error: (err) => {
          this.saving.set(false);
          this.error.set(err?.error || 'Le virement a été rejeté par les règles métier.');
        },
      });
  }
}
