import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../core/auth.service';
import { BankApiService, afterProjection, errorMessage } from '../../core/bank-api.service';
import {
  Beneficiary,
  NEXT_STATUSES,
  STATUS_LABELS,
  StoredEvent,
  Transfer,
  TransferRequest,
  TransferStatus,
} from '../../core/models';

@Component({
  selector: 'app-transfers',
  imports: [FormsModule, DatePipe, DecimalPipe],
  templateUrl: './transfers.page.html',
})
export class TransfersPage implements OnInit {
  private readonly api = inject(BankApiService);
  protected readonly auth = inject(AuthService);

  readonly statusLabels = STATUS_LABELS;
  readonly nextStatuses = NEXT_STATUSES;
  readonly statuses: TransferStatus[] = ['PENDING', 'EXECUTED', 'REJECTED', 'CANCELED'];
  readonly transfers = signal<Transfer[]>([]);
  readonly beneficiaries = signal<Beneficiary[]>([]);
  readonly beneficiaryNames = computed(
    () => new Map(this.beneficiaries().map((b) => [b.id, `${b.firstName} ${b.lastName}`])),
  );
  readonly loading = signal(false);
  readonly saving = signal(false);
  readonly error = signal('');
  readonly success = signal('');
  readonly history = signal<{ id: string; events: StoredEvent[] } | null>(null);

  filter: TransferStatus | '' = '';
  form: TransferRequest = this.emptyForm();

  readonly beneficiariesLoaded = signal(false);

  ngOnInit(): void {
    this.load();
  }

  private loadBeneficiaries(): void {
    this.api.beneficiaries().subscribe({
      next: (b) => {
        this.beneficiaries.set(b);
        this.beneficiariesLoaded.set(true);
      },
    });
  }

  /** Nom du bénéficiaire ; « supprimé » seulement si la liste a bien été chargée. */
  beneficiaryName(id: string): string {
    const name = this.beneficiaryNames().get(id);
    if (name) return name;
    return this.beneficiariesLoaded() ? 'Bénéficiaire supprimé' : `Bénéficiaire ${id.slice(0, 8)}`;
  }

  load(): void {
    if (!this.beneficiariesLoaded()) this.loadBeneficiaries();
    this.loading.set(true);
    this.api.transfers(this.filter).subscribe({
      next: (list) => {
        this.transfers.set(list);
        this.loading.set(false);
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.loading.set(false);
      },
    });
  }

  create(): void {
    this.error.set('');
    this.success.set('');
    this.saving.set(true);
    const body = { ...this.form, sourceRib: this.form.sourceRib.replace(/\s/g, '') };
    this.api.createTransfer(body).subscribe({
      next: () => {
        this.success.set(
          body.type === 'INSTANT' ? 'Virement instantané exécuté.' : 'Virement enregistré, en attente.',
        );
        this.saving.set(false);
        this.form = { ...this.emptyForm(), sourceRib: body.sourceRib };
        afterProjection(() => this.load());
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.saving.set(false);
      },
    });
  }

  change(t: Transfer, status: TransferStatus): void {
    this.error.set('');
    this.success.set('');
    this.api.changeStatus(t.id, status).subscribe({
      next: () => {
        this.success.set(`Virement ${STATUS_LABELS[status].toLowerCase()}.`);
        afterProjection(() => this.load());
      },
      error: (e) => this.error.set(errorMessage(e)),
    });
  }

  showHistory(t: Transfer): void {
    this.api.transferEvents(t.id).subscribe({
      next: (events) => this.history.set({ id: t.id, events }),
      error: (e) => this.error.set(errorMessage(e)),
    });
  }

  statusLabel(value: unknown): string {
    return STATUS_LABELS[value as TransferStatus] ?? String(value);
  }

  actionLabel(s: TransferStatus): string {
    return { EXECUTED: 'Exécuter', REJECTED: 'Rejeter', CANCELED: 'Annuler', PENDING: '' }[s];
  }

  private emptyForm(): TransferRequest {
    return { beneficiaryId: '', sourceRib: '', amount: null, description: '', type: 'NORMAL' };
  }
}
