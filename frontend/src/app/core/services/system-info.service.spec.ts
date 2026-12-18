import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { SystemInfoService } from './system-info.service';

describe('SystemInfoService', () => {
  let service: SystemInfoService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(SystemInfoService);
    http = TestBed.inject(HttpTestingController);
  });

  it('consulta /api/public/info', () => {
    let version = '';
    service.getInfo().subscribe((info) => (version = info.version));
    http.expectOne('/api/public/info').flush({ aplicacion: 'x', version: '0.1.0', horaServidor: '' });
    expect(version).toBe('0.1.0');
    http.verify();
  });
});
