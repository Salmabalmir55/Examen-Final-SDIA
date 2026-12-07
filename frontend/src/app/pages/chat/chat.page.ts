import { Component, ElementRef, effect, inject, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { BankApiService, errorMessage } from '../../core/bank-api.service';

interface Message {
  role: 'user' | 'assistant';
  text: string;
}

@Component({
  selector: 'app-chat',
  imports: [FormsModule],
  templateUrl: './chat.page.html',
})
export class ChatPage {
  private readonly api = inject(BankApiService);

  readonly messages = signal<Message[]>([
    {
      role: 'assistant',
      text: 'Bonjour ! Je peux consulter vos bénéficiaires et vos virements. Que voulez-vous savoir ?',
    },
  ]);
  readonly thinking = signal(false);
  readonly suggestions = [
    'Liste mes bénéficiaires',
    'Quels virements sont en attente ?',
    'Quel est le montant total des virements exécutés ?',
  ];
  question = '';

  private readonly scroller = viewChild<ElementRef<HTMLElement>>('scroller');

  constructor() {
    // Fait défiler la conversation jusqu'au dernier message.
    effect(() => {
      this.messages();
      this.thinking();
      const el = this.scroller()?.nativeElement;
      if (el) setTimeout(() => (el.scrollTop = el.scrollHeight));
    });
  }

  send(text = this.question): void {
    const message = text.trim();
    if (!message || this.thinking()) return;
    this.messages.update((m) => [...m, { role: 'user', text: message }]);
    this.question = '';
    this.thinking.set(true);
    this.api.chat(message).subscribe({
      next: (r) => {
        this.messages.update((m) => [...m, { role: 'assistant', text: r.answer }]);
        this.thinking.set(false);
      },
      error: (e) => {
        this.messages.update((m) => [...m, { role: 'assistant', text: errorMessage(e) }]);
        this.thinking.set(false);
      },
    });
  }
}
