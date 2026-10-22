import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Bot } from './bot';

describe('Bot', () => {
  let component: Bot;
  let fixture: ComponentFixture<Bot>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Bot],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(Bot);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should display the accounts returned for the account list request', () => {
    const http = TestBed.inject(HttpTestingController);

    component.query = 'Liste des comptes bancaires';
    component.send();

    const request = http.expectOne('http://localhost:9999/EBANK-SERVICE/accounts');
    request.flush([
      {
        id: 'account-1',
        type: 'SAVING_ACCOUNT',
        balance: 1250,
        customerId: 1,
      },
    ]);

    expect(component.messages()[1].content).toContain('account-1');
    expect(component.messages()[1].content).toContain('Épargne');
    expect(component.messages()[1].content).toMatch(/1[.\u202f ]250,00 MAD/);
    http.verify();
  });

  it('should send other questions to the chatbot gateway route', () => {
    const http = TestBed.inject(HttpTestingController);

    component.query = 'Bonjour';
    component.send();

    const request = http.expectOne(
      'http://localhost:9999/EBANK-BOT/chatStream?query=Bonjour'
    );
    request.flush('Bonjour, comment puis-je vous aider ?');

    expect(component.messages()[1].content).toContain('Bonjour');
    http.verify();
  });
});
