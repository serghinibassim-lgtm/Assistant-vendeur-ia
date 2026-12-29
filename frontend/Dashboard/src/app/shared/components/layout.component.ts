import { Component, OnInit, computed, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterOutlet, RouterLink, RouterLinkActive } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { ToastContainerComponent } from './toast-container.component';

interface NavItem {
  label: string;
  path: string;
  icon: string;
}

interface NavGroup {
  title: string;
  items: NavItem[];
}

@Component({
  selector: 'app-layout',
  standalone: true,
  imports: [CommonModule, RouterOutlet, RouterLink, RouterLinkActive, ToastContainerComponent],
  templateUrl: './layout.component.html'
})
export class LayoutComponent implements OnInit {
  readonly sidebarOpen = signal(false);

  readonly groups: NavGroup[] = [
    {
      title: 'Général',
      items: [
        { label: 'Tableau de bord', path: '/dashboard', icon: 'grid' },
        { label: 'Commandes', path: '/orders', icon: 'receipt' },
        { label: 'Clients', path: '/customers', icon: 'users' },
      ]
    },
    {
      title: 'Boutique',
      items: [
        { label: 'Produits', path: '/products', icon: 'box' },
        { label: 'Catégories', path: '/categories', icon: 'tag' },
        { label: 'Stock', path: '/stock', icon: 'layers' },
      ]
    },
    {
      title: 'Assistant IA',
      items: [
        { label: 'Inbox', path: '/inbox', icon: 'chat' },
        { label: 'Paramètres', path: '/settings', icon: 'settings' },
      ]
    }
  ];

  readonly displayName = computed(() => {
    const user = this.auth.currentUser();
    if (!user) {
      return 'Vendeur';
    }
    const fullName = `${user.firstname ?? ''} ${user.lastname ?? ''}`.trim();
    return fullName || user.email;
  });

  readonly initials = computed(() => {
    const user = this.auth.currentUser();
    const source = user ? `${user.firstname ?? ''} ${user.lastname ?? ''}`.trim() || user.email : 'V';
    return source
      .split(/\s+/)
      .slice(0, 2)
      .map((part) => part.charAt(0).toUpperCase())
      .join('');
  });

  readonly roleLabel = computed(() => {
    const roles = this.auth.currentUser()?.roles ?? [];
    if (roles.some((r) => r === 'ROLE_ADMIN' || r === 'ADMIN')) {
      return 'Administrateur';
    }
    if (roles.some((r) => r === 'ROLE_SELLER' || r === 'SELLER')) {
      return 'Vendeur';
    }
    return 'Utilisateur';
  });

  constructor(public auth: AuthService) {}

  ngOnInit(): void {
    if (!this.auth.currentUser()) {
      this.auth.me().subscribe({
        error: () => this.auth.clearSession()
      });
    }
  }

  closeSidebar(): void {
    this.sidebarOpen.set(false);
  }

  logout(): void {
    this.auth.logout();
  }
}
