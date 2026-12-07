import { Routes } from '@angular/router';
import { BeneficiariesPage } from './pages/beneficiaries/beneficiaries.page';
import { ChatPage } from './pages/chat/chat.page';
import { TransfersPage } from './pages/transfers/transfers.page';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'beneficiaires' },
  { path: 'beneficiaires', component: BeneficiariesPage, title: 'Bénéficiaires' },
  { path: 'virements', component: TransfersPage, title: 'Virements' },
  { path: 'assistant', component: ChatPage, title: 'Assistant' },
  { path: '**', redirectTo: 'beneficiaires' },
];
