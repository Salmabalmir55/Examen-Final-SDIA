import { Routes } from '@angular/router';
import { authGuard } from './core/auth.guard';
import { BeneficiariesPage } from './pages/beneficiaries/beneficiaries.page';
import { ChatPage } from './pages/chat/chat.page';
import { LoginPage } from './pages/login/login.page';
import { TransfersPage } from './pages/transfers/transfers.page';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'virements' },
  { path: 'connexion', component: LoginPage, title: 'Connexion' },
  { path: 'beneficiaires', component: BeneficiariesPage, title: 'Bénéficiaires', canActivate: [authGuard] },
  { path: 'virements', component: TransfersPage, title: 'Virements', canActivate: [authGuard] },
  { path: 'assistant', component: ChatPage, title: 'Assistant', canActivate: [authGuard] },
  { path: '**', redirectTo: 'virements' },
];
