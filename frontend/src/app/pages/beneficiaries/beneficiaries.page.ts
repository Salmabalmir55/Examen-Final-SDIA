import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../core/auth.service';
import { BankApiService, afterProjection, errorMessage } from '../../core/bank-api.service';
import { Beneficiary, BeneficiaryRequest, PERSON_TYPE_LABELS } from '../../core/models';

@Component({
  selector: 'app-beneficiaries',
  imports: [FormsModule],
  templateUrl: './beneficiaries.page.html',
})
export class BeneficiariesPage implements OnInit {
  private readonly api = inject(BankApiService);
  protected readonly auth = inject(AuthService);

  readonly labels = PERSON_TYPE_LABELS;
  readonly items = signal<Beneficiary[]>([]);
  readonly loading = signal(false);
  readonly saving = signal(false);
  readonly error = signal('');
  readonly success = signal('');
  readonly editingId = signal<string | null>(null);

  keyword = '';
  form: BeneficiaryRequest = this.emptyForm();

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.api.beneficiaries(this.keyword.trim()).subscribe({
      next: (list) => {
        this.items.set(list);
        this.loading.set(false);
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.loading.set(false);
      },
    });
  }

  save(): void {
    this.error.set('');
    this.success.set('');
    this.saving.set(true);
    const body = { ...this.form, rib: this.form.rib.replace(/\s/g, '') };
    const id = this.editingId();
    const request = id ? this.api.updateBeneficiary(id, body) : this.api.createBeneficiary(body);
    request.subscribe({
      next: () => {
        this.success.set(id ? 'Bénéficiaire modifié.' : 'Bénéficiaire ajouté.');
        this.saving.set(false);
        this.cancelEdit();
        afterProjection(() => this.load());
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.saving.set(false);
      },
    });
  }

  edit(b: Beneficiary): void {
    this.editingId.set(b.id);
    this.form = { firstName: b.firstName, lastName: b.lastName, rib: b.rib, type: b.type };
    this.success.set('');
    this.error.set('');
  }

  cancelEdit(): void {
    this.editingId.set(null);
    this.form = this.emptyForm();
  }

  remove(b: Beneficiary): void {
    if (!confirm(`Supprimer le bénéficiaire ${b.firstName} ${b.lastName} ?`)) return;
    this.api.deleteBeneficiary(b.id).subscribe({
      next: () => {
        this.success.set('Bénéficiaire supprimé.');
        afterProjection(() => this.load());
      },
      error: (e) => this.error.set(errorMessage(e)),
    });
  }

  private emptyForm(): BeneficiaryRequest {
    return { firstName: '', lastName: '', rib: '', type: 'PHYSICAL' };
  }
}
