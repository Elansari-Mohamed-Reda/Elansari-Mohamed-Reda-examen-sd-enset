import { Injectable, inject, signal } from '@angular/core';
import Keycloak from 'keycloak-js';

@Injectable({ providedIn: 'root' })
export class AuthStateService {
  private readonly keycloak = inject(Keycloak);

  readonly authenticated = signal<boolean>(false);
  readonly username = signal<string>('');
  readonly roles = signal<string[]>([]);
  readonly isAdmin = signal<boolean>(false);

  constructor() {
    this.syncFromKeycloak();
  }

  syncFromKeycloak(): void {
    const auth = Boolean(this.keycloak.authenticated);
    this.authenticated.set(auth);
    if (auth && this.keycloak.tokenParsed) {
      const parsed = this.keycloak.tokenParsed as Record<string, unknown>;
      const preferred = (parsed['preferred_username'] as string) || 'client';
      const realmRoles = ((parsed['realm_access'] as { roles?: string[] })?.roles) ?? [];
      this.username.set(preferred);
      this.roles.set(realmRoles);
      this.isAdmin.set(realmRoles.includes('ADMIN'));
    } else {
      this.username.set('');
      this.roles.set([]);
      this.isAdmin.set(false);
    }
  }

  async login(): Promise<void> {
    await this.keycloak.login({ redirectUri: window.location.href });
  }

  async logout(): Promise<void> {
    await this.keycloak.logout({ redirectUri: window.location.origin });
  }
}
