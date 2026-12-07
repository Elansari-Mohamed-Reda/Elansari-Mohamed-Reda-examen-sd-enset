import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Beneficiary } from '../../models/banking.models';
import { BeneficiaryService } from '../../services/beneficiary.service';

@Component({
  selector: 'app-beneficiaries',
  imports: [RouterLink, FormsModule],
  templateUrl: './beneficiaries.html',
})
export class Beneficiaries implements OnInit {
  private readonly beneficiaryService = inject(BeneficiaryService);

  readonly beneficiaries = signal<Beneficiary[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly success = signal('');
  searchTerm = '';

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set('');
    const request$ = this.searchTerm.trim()
      ? this.beneficiaryService.search(this.searchTerm.trim())
      : this.beneficiaryService.getAll();

    request$.subscribe({
      next: (data) => {
        this.beneficiaries.set(data);
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(err?.error || 'Erreur lors du chargement des bénéficiaires.');
        this.loading.set(false);
      },
    });
  }

  resetSearch(): void {
    this.searchTerm = '';
    this.load();
  }

  deleteBeneficiary(b: Beneficiary): void {
    if (!confirm(`Supprimer le bénéficiaire ${b.nom} ${b.prenom} ?`)) {
      return;
    }
    this.error.set('');
    this.success.set('');
    this.beneficiaryService.delete(b.id).subscribe({
      next: () => {
        this.success.set(`Bénéficiaire ${b.nom} ${b.prenom} supprimé.`);
        setTimeout(() => this.load(), 350);
      },
      error: (err) => {
        this.error.set(err?.error || 'Impossible de supprimer ce bénéficiaire.');
      },
    });
  }
}
