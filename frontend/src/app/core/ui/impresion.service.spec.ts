import { TestBed } from '@angular/core/testing';
import { CajaDetalle } from '../api/cajas.api';
import { Comprobante } from '../api/pagos.api';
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

  it('genera el comprobante con descuento, forma de pago, recibido y vuelto', () => {
    const base = datos();
    const comprobante: Comprobante = {
      ticket: { ...base.ticket, estado: 'FINALIZADO', fechaSalida: '2026-12-18T17:30:00Z', minutosPermanencia: 150 },
      encabezado: base.encabezado,
      pago: {
        id: 9, numeroComprobante: 'C-000045', ticketId: 1, ticketNumero: 'T-000123', placa: 'PBA1234', cajaId: 3,
        cajaNumero: 'CJ-000003', subtotal: 3, descuentoCodigo: 'CONV', descuentoNombre: 'Convenio', valorDescuento: 0.3,
        descuentoAutorizadoPor: null, total: 2.7, totalRecibido: 5, vuelto: 2.3, estado: 'CONFIRMADO',
        fechaPago: '2026-12-18T17:30:00Z', usuario: 'cajero1', anuladoPor: null, anuladoEn: null, motivoAnulacion: null,
        detalles: [{ metodoPagoId: 1, metodoPago: 'Efectivo', categoria: 'EFECTIVO', monto: 2.7, montoRecibido: 5,
          vuelto: 2.3, referencia: null }],
      },
    };
    const html = TestBed.inject(ImpresionService).htmlComprobante(comprobante);
    expect(html).toContain('COMPROBANTE DE PAGO');
    expect(html).toContain('C-000045');
    expect(html).toContain('2 h 30 min');
    expect(html).toContain('Descuento Convenio');
    expect(html).toMatch(/Vuelto<\/span><span>\$\s?2,30/);
    expect(html).not.toContain('ANULADO');
  });

  it('genera el reporte de cierre con arqueo, faltante y movimientos manuales', () => {
    const detalle: CajaDetalle = {
      caja: { id: 3, parqueaderoId: 1, numero: 'CJ-000003', usuarioId: 5, usuario: 'cajero1', usuarioNombre: 'Ana Pérez',
        estado: 'CERRADA', fechaApertura: '2026-12-18T13:00:00Z', montoInicial: 20, observacionesApertura: null,
        fechaCierre: '2026-12-18T21:00:00Z' },
      resumen: { saldoInicial: 20, totalEfectivo: 30, totalTarjeta: 12, totalTransferencia: 0, totalOtros: 0,
        totalCobrado: 42, totalIngresosManuales: 0, totalEgresos: 0, totalGastos: 2, totalRetiros: 10, totalAjustes: 0,
        saldoEsperado: 38, cantidadPagos: 14, cantidadMovimientos: 16 },
      cierre: { id: 1, saldoInicial: 20, totalEfectivo: 30, totalTarjeta: 12, totalTransferencia: 0, totalOtros: 0,
        totalIngresosManuales: 0, totalEgresos: 2, totalRetiros: 10, totalAjustes: 0, saldoEsperado: 38,
        saldoDeclarado: 37, diferencia: -1, detalleArqueo: { '20': 1, '10': 1, '5': 1, '1': 2 }, cantidadTickets: 14,
        observaciones: 'Cambio mal entregado', usuario: 'cajero1', supervisadoPor: 'super1',
        fechaCierre: '2026-12-18T21:00:00Z' },
      diferenciaTolerada: 0,
      encabezado: datos().encabezado,
    };
    const html = TestBed.inject(ImpresionService).htmlCierre(detalle, [
      { id: 1, tipo: 'RETIRO', naturaleza: 'SALIDA', metodoPago: 'Efectivo', categoria: 'EFECTIVO', monto: 10,
        pagoId: null, numeroComprobante: null, concepto: 'Depósito <banco>', referencia: null,
        movimientoRevertidoId: null, revertido: false, usuario: 'cajero1', autorizadoPor: null,
        fecha: '2026-12-18T18:00:00Z' },
    ]);
    expect(html).toContain('CIERRE DE CAJA');
    expect(html).toContain('FALTANTE');
    expect(html).toContain('2 × ');
    expect(html).toContain('Supervisó: super1');
    expect(html).toContain('Depósito &lt;banco&gt;');
    expect(html).toContain('14 cobro(s)');
  });
});
