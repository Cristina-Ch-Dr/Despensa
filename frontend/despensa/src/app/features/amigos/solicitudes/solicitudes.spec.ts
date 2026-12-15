import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AvisosService } from '../../../core/services/avisos.service';
import { Solicitudes } from './solicitudes';

describe('Solicitudes', () => {
  let component: Solicitudes;
  let fixture: ComponentFixture<Solicitudes>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Solicitudes],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(Solicitudes);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('confirma con un aviso que la solicitud se ha enviado y no deja el mensaje en la página', async () => {
    const http = TestBed.inject(HttpTestingController);
    const elemento = fixture.nativeElement as HTMLElement;
    const input = elemento.querySelector('#emailDestinatario') as HTMLInputElement;
    input.value = 'Bea@Ejemplo.com';

    elemento.querySelector('form')!.dispatchEvent(new SubmitEvent('submit', { cancelable: true }));
    http.expectOne({ method: 'POST', url: '/api/amigos/solicitudes' }).flush({});
    await fixture.whenStable();

    expect(TestBed.inject(AvisosService).avisos().map((aviso) => aviso.mensaje)).toEqual([
      'Solicitud enviada a bea@ejemplo.com.',
    ]);
    expect(elemento.textContent).not.toContain('Solicitud enviada a');
  });
});
