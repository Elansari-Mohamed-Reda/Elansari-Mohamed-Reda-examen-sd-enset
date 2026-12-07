import { Routes } from '@angular/router';
import { canActivateAuthRole } from './guards/auth.guard';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
  {
    path: 'dashboard',
    canActivate: [canActivateAuthRole],
    data: { roles: ['CLIENT', 'ADMIN'] },
    loadComponent: () => import('./components/dashboard/dashboard').then((m) => m.Dashboard),
  },
  {
    path: 'beneficiaries',
    canActivate: [canActivateAuthRole],
    data: { roles: ['CLIENT', 'ADMIN'] },
    loadComponent: () => import('./components/beneficiaries/beneficiaries').then((m) => m.Beneficiaries),
  },
  {
    path: 'beneficiaries/new',
    canActivate: [canActivateAuthRole],
    data: { roles: ['CLIENT', 'ADMIN'] },
    loadComponent: () => import('./components/beneficiary-form/beneficiary-form').then((m) => m.BeneficiaryForm),
  },
  {
    path: 'beneficiaries/edit/:id',
    canActivate: [canActivateAuthRole],
    data: { roles: ['CLIENT', 'ADMIN'] },
    loadComponent: () => import('./components/beneficiary-form/beneficiary-form').then((m) => m.BeneficiaryForm),
  },
  {
    path: 'beneficiaries/:id',
    canActivate: [canActivateAuthRole],
    data: { roles: ['CLIENT', 'ADMIN'] },
    loadComponent: () => import('./components/beneficiary-details/beneficiary-details').then((m) => m.BeneficiaryDetails),
  },
  {
    path: 'transfers',
    canActivate: [canActivateAuthRole],
    data: { roles: ['CLIENT', 'ADMIN'] },
    loadComponent: () => import('./components/transfers/transfers').then((m) => m.Transfers),
  },
  {
    path: 'transfers/new',
    canActivate: [canActivateAuthRole],
    data: { roles: ['CLIENT', 'ADMIN'] },
    loadComponent: () => import('./components/transfer-form/transfer-form').then((m) => m.TransferForm),
  },
  {
    path: 'transfers/:id',
    canActivate: [canActivateAuthRole],
    data: { roles: ['CLIENT', 'ADMIN'] },
    loadComponent: () => import('./components/transfer-details/transfer-details').then((m) => m.TransferDetails),
  },
  {
    path: 'assistant',
    canActivate: [canActivateAuthRole],
    data: { roles: ['CLIENT', 'ADMIN'] },
    loadComponent: () => import('./components/assistant/assistant').then((m) => m.Assistant),
  },
  { path: '**', redirectTo: 'dashboard' },
];
