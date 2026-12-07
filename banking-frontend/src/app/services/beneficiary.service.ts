import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import {
  Beneficiary,
  CreateBeneficiaryPayload,
  DomainEventRecord,
  UpdateBeneficiaryPayload,
} from '../models/banking.models';

@Injectable({ providedIn: 'root' })
export class BeneficiaryService {
  private readonly http = inject(HttpClient);
  private readonly queryBase = `${environment.apiBaseUrl}/query/beneficiaries`;
  private readonly commandBase = `${environment.apiBaseUrl}/commands/beneficiaries`;

  getAll(): Observable<Beneficiary[]> {
    return this.http.get<Beneficiary[]>(`${this.queryBase}/all`);
  }

  search(term: string): Observable<Beneficiary[]> {
    const params = new HttpParams().set('q', term);
    return this.http.get<Beneficiary[]>(`${this.queryBase}/search`, { params });
  }

  getById(id: string): Observable<Beneficiary> {
    return this.http.get<Beneficiary>(`${this.queryBase}/${id}`);
  }

  create(payload: CreateBeneficiaryPayload): Observable<string> {
    return this.http.post(`${this.commandBase}/create`, payload, { responseType: 'text' });
  }

  update(payload: UpdateBeneficiaryPayload): Observable<string> {
    return this.http.put(`${this.commandBase}/update`, payload, { responseType: 'text' });
  }

  delete(id: string): Observable<string> {
    return this.http.delete(`${this.commandBase}/${id}`, { responseType: 'text' });
  }

  getEvents(id: string): Observable<DomainEventRecord[]> {
    return this.http.get<DomainEventRecord[]>(`${this.commandBase}/events/${id}`);
  }
}
