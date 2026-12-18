import { TestBed } from '@angular/core/testing';
import { ImpresionTicket } from '../api/tickets.api';
import { ImpresionService } from './impresion.service';

const datos = (extra: Partial<ImpresionTicket['encabezado']> = {}): ImpresionTicket => ({
  ticket: {
    id: 1, parqueaderoId: 1, numero: 'T-000123', codigoQr: '6f1c2a4e-6c1b-4b7e-9d8b-0a5c3e2f1d00', placa: 'PBA1234',
    tipoVehiculoId: 2, tipoVehiculoNombre: 'Automóvil', tipoVehiculoIcono: null, tarifaId: 1, tarifaNombre: 'General',
    espacioId: null, espacioCodigo: 'A-001', estado: 'ACTIVO', fechaIngreso: '2026-12-18T15:00:00Z', fechaSalida: null,
    minutosPermanencia: null, valorCalculado: null, valorDescuento: 0, valorTotal: null, usuarioIngreso: 'operador',
    usuarioSalida: null, observaciones: null, anuladoPor: null, anuladoEn: null, motivoAnulacion: null,
  },
  encabezado: {
    nombre: 'Parqueadero <Centro>', ruc: null, direccion: 'Av. Principal', telefono: null, logoUrl: null,
    zonaHoraria: 'America/Guayaquil', moneda: 'USD', anchoMm: 80, mostrarLogo: true, mostrarQr: true,
    mostrarBarras: true, mensaje: 'Gracias por su visita', pie: null, ...extra,
  },
  tarifa: ['$1.00 por hora o fracción'],
});

describe('ImpresionService', () => {
  it('genera el ticket con QR, código de barras y datos escapados', async () => {
    const html = await TestBed.inject(ImpresionService).htmlTicket(datos());
    expect(html).toContain('size: 80mm auto');
    expect(html).toContain('T-000123');
    expect(html).toContain('PBA1234');
    expect(html).toContain('Parqueadero &lt;Centro&gt;');
    expect(html).toContain('data:image/png;base64');
    expect(html).toContain('<svg');
    expect(html).toContain('10:00'); // hora local de Guayaquil (UTC-5)
    expect(html).toContain('Gracias por su visita');
  });

  it('respeta el ancho de 58 mm y oculta QR y barras si se desactivan', async () => {
    const html = await TestBed.inject(ImpresionService)
      .htmlTicket(datos({ anchoMm: 58, mostrarQr: false, mostrarBarras: false }));
    expect(html).toContain('size: 58mm auto');
    expect(html).not.toContain('data:image/png');
    expect(html).not.toContain('<svg');
  });
});
