import { Component, HostListener, computed, input, output } from '@angular/core';
import { CommonModule } from '@angular/common';

export type ModalSize = 'sm' | 'md' | 'lg' | 'xl';

@Component({
  selector: 'app-modal',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './modal.component.html'
})
export class ModalComponent {
  readonly open = input(false);
  readonly title = input('');
  readonly subtitle = input('');
  readonly size = input<ModalSize>('lg');
  readonly cancelled = output<void>();

  readonly maxWidthClass = computed(() => {
    switch (this.size()) {
      case 'sm': return 'max-w-md';
      case 'md': return 'max-w-xl';
      case 'xl': return 'max-w-4xl';
      default: return 'max-w-2xl';
    }
  });

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.open()) {
      this.cancelled.emit();
    }
  }
}
