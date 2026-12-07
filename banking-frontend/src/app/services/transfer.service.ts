import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import {
  ChangeTransferStatusPayload,
  CreateTransferPayload,
  DomainEventRecord,
  Transfer,
  TransferStatus,
} from '../models/banking.models';

@Injectable({ providedIn: 'root' })
export class TransferService {
  private readonly http = inject(HttpClient);
  private readonly queryBase = `${environment.apiBaseUrl}/query/transfers`;
  private readonly commandBase = `${environment.apiBaseUrl}/commands/transfers`;

  getAll(status?: TransferStatus | ''): Observable<Transfer[]> {
    let params = new HttpParams();
    if (status) {
      params = params.set('status', status);
    }
    return this.http.get<Transfer[]>(`${this.queryBase}/all`, { params });
  }

  getById(id: string): Observable<Transfer> {
    return this.http.get<Transfer>(`${this.queryBase}/${id}`);
  }

  create(payload: CreateTransferPayload): Observable<string> {
    return this.http.post(`${this.commandBase}/create`, payload, { responseType: 'text' });
  }

  changeStatus(payload: ChangeTransferStatusPayload): Observable<string> {
    return this.http.put(`${this.commandBase}/status`, payload, { responseType: 'text' });
  }

  getEvents(id: string): Observable<DomainEventRecord[]> {
    return this.http.get<DomainEventRecord[]>(`${this.commandBase}/events/${id}`);
  }
}
