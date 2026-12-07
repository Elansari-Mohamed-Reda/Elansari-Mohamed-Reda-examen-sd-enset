import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { TypePersonne } from '../../models/banking.models';
import { BeneficiaryService } from '../../services/beneficiary.service';

@Component({
  selector: 'app-beneficiary-form',
  imports: [FormsModule, RouterLink],
  templateUrl: './beneficiary-form.html',
})
export class BeneficiaryForm implements OnInit {
  private readonly beneficiaryService = inject(BeneficiaryService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  readonly isEdit = signal(false);
  readonly saving = signal(false);
  readonly error = signal('');
  beneficiaryId = '';

  nom = '';
  prenom = '';
  rib = '';
  typePersonne: TypePersonne = 'PHYSIQUE';

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (id) {
      this.isEdit.set(true);
      this.beneficiaryId = id;
      this.beneficiaryService.getById(id).subscribe({
        next: (b) => {
          this.nom = b.nom;
          this.prenom = b.prenom;
          this.rib = b.rib;
          this.typePersonne = b.typePersonne;
        },
        error: (err) => {
          this.error.set(err?.error || 'Impossible de charger ce bénéficiaire.');
        },
      });
    }
  }

  fillSampleRib(valid: boolean): void {
    this.rib = valid ? '011780000012345678901234' : '000000123456789012345678';
  }

  submit(): void {
    this.error.set('');
    this.saving.set(true);
    const payload = {
      nom: this.nom,
      prenom: this.prenom,
      rib: this.rib,
      typePersonne: this.typePersonne,
    };

    const obs$ = this.isEdit()
      ? this.beneficiaryService.update({ beneficiaryId: this.beneficiaryId, ...payload })
      : this.beneficiaryService.create(payload);

    obs$.subscribe({
      next: () => {
        this.saving.set(false);
        this.router.navigate(['/beneficiaries']);
      },
      error: (err) => {
        this.saving.set(false);
        this.error.set(err?.error || 'Erreur lors de la validation du bénéficiaire.');
      },
    });
  }
}
