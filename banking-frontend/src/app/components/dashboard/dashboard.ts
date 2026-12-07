import { AfterViewInit, Component, ElementRef, OnDestroy, OnInit, ViewChild, computed, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { Chart, registerables } from 'chart.js';
import { forkJoin } from 'rxjs';
import { Beneficiary, Transfer } from '../../models/banking.models';
import { BeneficiaryService } from '../../services/beneficiary.service';
import { TransferService } from '../../services/transfer.service';

Chart.register(...registerables);

@Component({
  selector: 'app-dashboard',
  imports: [RouterLink, DatePipe, DecimalPipe],
  templateUrl: './dashboard.html',
})
export class Dashboard implements OnInit, AfterViewInit, OnDestroy {
  private readonly beneficiaryService = inject(BeneficiaryService);
  private readonly transferService = inject(TransferService);

  @ViewChild('statusChart') statusChartRef?: ElementRef<HTMLCanvasElement>;
  private chart?: Chart;

  readonly loading = signal(true);
  readonly error = signal('');
  readonly beneficiaries = signal<Beneficiary[]>([]);
  readonly transfers = signal<Transfer[]>([]);

  readonly totalVolume = computed(() =>
    this.transfers()
      .filter((t) => t.etat === 'EXECUTED')
      .reduce((acc, t) => acc + Number(t.montant || 0), 0),
  );

  readonly pendingCount = computed(() => this.transfers().filter((t) => t.etat === 'PENDING').length);
  readonly executedCount = computed(() => this.transfers().filter((t) => t.etat === 'EXECUTED').length);
  readonly rejectedCount = computed(() => this.transfers().filter((t) => t.etat === 'REJECTED').length);
  readonly canceledCount = computed(() => this.transfers().filter((t) => t.etat === 'CANCELED').length);

  readonly recentTransfers = computed(() => this.transfers().slice(0, 6));

  ngOnInit(): void {
    this.loadData();
  }

  ngAfterViewInit(): void {
    this.renderChart();
  }

  ngOnDestroy(): void {
    this.chart?.destroy();
  }

  loadData(): void {
    this.loading.set(true);
    this.error.set('');
    forkJoin({
      beneficiaries: this.beneficiaryService.getAll(),
      transfers: this.transferService.getAll(),
    }).subscribe({
      next: ({ beneficiaries, transfers }) => {
        this.beneficiaries.set(beneficiaries);
        this.transfers.set(transfers);
        this.loading.set(false);
        setTimeout(() => this.renderChart(), 0);
      },
      error: (err) => {
        this.error.set(err?.error || 'Impossible de charger les données du tableau de bord.');
        this.loading.set(false);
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

  private renderChart(): void {
    if (!this.statusChartRef?.nativeElement) {
      return;
    }
    this.chart?.destroy();
    const ctx = this.statusChartRef.nativeElement.getContext('2d');
    if (!ctx) return;

    this.chart = new Chart(ctx, {
      type: 'doughnut',
      data: {
        labels: ['Exécutés', 'En attente', 'Rejetés', 'Annulés'],
        datasets: [
          {
            data: [
              this.executedCount(),
              this.pendingCount(),
              this.rejectedCount(),
              this.canceledCount(),
            ],
            backgroundColor: ['#198754', '#f59e0b', '#dc3545', '#64748b'],
            borderWidth: 2,
          },
        ],
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        plugins: {
          legend: { position: 'bottom' },
        },
      },
    });
  }
}
