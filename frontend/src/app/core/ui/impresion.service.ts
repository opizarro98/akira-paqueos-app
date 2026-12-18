import { Injectable } from '@angular/core';
import JsBarcode from 'jsbarcode';
import QRCode from 'qrcode';
import { CajaDetalle, TIPOS_MOVIMIENTO, MovimientoCaja } from '../api/cajas.api';
import { Comprobante } from '../api/pagos.api';
import { EncabezadoImpresion, ImpresionTicket } from '../api/tickets.api';

/**
 * Impresión de tickets, comprobantes de pago y cierres de caja en impresoras térmicas de 58 u 80 mm.
 * Genera un documento HTML autocontenido en un iframe oculto y abre el diálogo de impresión.
 */
@Injectable({ providedIn: 'root' })
export class ImpresionService {
  async imprimirTicket(datos: ImpresionTicket): Promise<void> {
    this.imprimirHtml(await this.htmlTicket(datos));
  }

  async htmlTicket({ ticket, encabezado: e, tarifa }: ImpresionTicket): Promise<string> {
    const fecha = new Intl.DateTimeFormat('es-EC', { timeZone: e.zonaHoraria, dateStyle: 'short' });
    const hora = new Intl.DateTimeFormat('es-EC', { timeZone: e.zonaHoraria, timeStyle: 'short' });
    const ingreso = new Date(ticket.fechaIngreso);
    const qr = e.mostrarQr
      ? await QRCode.toDataURL(ticket.codigoQr, { margin: 0, width: 220, errorCorrectionLevel: 'M' })
      : null;
    const barras = e.mostrarBarras ? this.codigoBarras(ticket.numero) : null;
    const ancho = e.anchoMm === 58 ? 48 : 72;

    return `<!DOCTYPE html><html lang="es"><head><meta charset="utf-8"><title>${esc(ticket.numero)}</title>
<style>
  @page { size: ${e.anchoMm}mm auto; margin: 0; }
  * { box-sizing: border-box; }
  body { margin: 0; padding: 3mm ${(e.anchoMm - ancho) / 2}mm; width: ${e.anchoMm}mm;
    font: ${e.anchoMm === 58 ? 10 : 12}px/1.35 'DejaVu Sans Mono', 'Courier New', monospace; color: #000; }
  .c { text-align: center; } .b { font-weight: 700; }
  .logo { max-width: 60%; max-height: 20mm; display: block; margin: 0 auto 2mm; }
  .titulo { font-size: 1.25em; font-weight: 700; }
  .numero { font-size: 1.6em; font-weight: 700; letter-spacing: 1px; margin: 1mm 0; }
  .placa { font-size: 2em; font-weight: 700; letter-spacing: 2px; border: 2px solid #000; padding: 1mm 0; margin: 2mm 0; }
  hr { border: 0; border-top: 1px dashed #000; margin: 2mm 0; }
  .fila { display: flex; justify-content: space-between; gap: 2mm; }
  .qr { width: ${e.anchoMm === 58 ? 30 : 38}mm; display: block; margin: 2mm auto; }
  .barras svg { width: 100%; height: auto; }
  ul { margin: 0; padding-left: 4mm; }
  .pequeno { font-size: 0.85em; }
</style></head><body>
  ${e.mostrarLogo && e.logoUrl ? `<img class="logo" src="${esc(e.logoUrl)}" alt="">` : ''}
  <div class="c titulo">${esc(e.nombre)}</div>
  ${e.ruc ? `<div class="c pequeno">RUC ${esc(e.ruc)}</div>` : ''}
  <div class="c pequeno">${esc(e.direccion)}</div>
  ${e.telefono ? `<div class="c pequeno">Tel. ${esc(e.telefono)}</div>` : ''}
  <hr>
  <div class="c">TICKET DE INGRESO</div>
  <div class="c numero">${esc(ticket.numero)}</div>
  <div class="c placa">${esc(ticket.placa)}</div>
  <div class="fila"><span>Vehículo:</span><span class="b">${esc(ticket.tipoVehiculoNombre)}</span></div>
  <div class="fila"><span>Fecha:</span><span class="b">${fecha.format(ingreso)}</span></div>
  <div class="fila"><span>Hora ingreso:</span><span class="b">${hora.format(ingreso)}</span></div>
  ${ticket.espacioCodigo ? `<div class="fila"><span>Espacio:</span><span class="b">${esc(ticket.espacioCodigo)}</span></div>` : ''}
  <hr>
  <div class="b">Tarifa: ${esc(ticket.tarifaNombre)}</div>
  <ul class="pequeno">${tarifa.map((l) => `<li>${esc(l)}</li>`).join('')}</ul>
  ${qr ? `<img class="qr" src="${qr}" alt="QR">` : ''}
  ${barras ? `<div class="barras">${barras}</div>` : ''}
  ${e.mensaje ? `<hr><div class="c">${esc(e.mensaje)}</div>` : ''}
  ${e.pie ? `<div class="c pequeno">${esc(e.pie)}</div>` : ''}
  <div class="c pequeno">Atendido por ${esc(ticket.usuarioIngreso)}</div>
</body></html>`;
  }

  imprimirComprobante(datos: Comprobante): void {
    this.imprimirHtml(this.htmlComprobante(datos));
  }

  /** Comprobante de pago: tiempos, valores, formas de pago, recibido y vuelto. */
  htmlComprobante({ pago, ticket, encabezado: e }: Comprobante): string {
    const f = formateadores(e);
    const minutos = ticket.minutosPermanencia ?? 0;
    const formas = pago.detalles.map((d) => `
      <div class="fila"><span>${esc(d.metodoPago)}</span><span>${f.dinero(d.monto)}</span></div>
      ${d.referencia ? `<div class="pequeno">Ref. ${esc(d.referencia)}</div>` : ''}
      ${d.montoRecibido != null ? `<div class="fila pequeno"><span>Recibido</span><span>${f.dinero(d.montoRecibido)}</span></div>` : ''}
      ${d.vuelto > 0 ? `<div class="fila b"><span>Vuelto</span><span>${f.dinero(d.vuelto)}</span></div>` : ''}`).join('');
    return documento(e, pago.numeroComprobante, `
  <div class="c b">COMPROBANTE DE PAGO</div>
  <div class="c numero">${esc(pago.numeroComprobante)}</div>
  ${pago.estado === 'ANULADO' ? '<div class="c anulado">ANULADO</div>' : ''}
  <div class="fila"><span>Fecha:</span><span>${f.fechaHora(pago.fechaPago)}</span></div>
  <div class="fila"><span>Ticket:</span><span class="b">${esc(ticket.numero)}</span></div>
  <div class="fila"><span>Placa:</span><span class="b">${esc(ticket.placa)}</span></div>
  <div class="fila"><span>Vehículo:</span><span>${esc(ticket.tipoVehiculoNombre)}</span></div>
  <hr>
  <div class="fila"><span>Ingreso:</span><span>${f.fechaHora(ticket.fechaIngreso)}</span></div>
  <div class="fila"><span>Salida:</span><span>${ticket.fechaSalida ? f.fechaHora(ticket.fechaSalida) : ''}</span></div>
  <div class="fila"><span>Permanencia:</span><span>${duracion(minutos)}</span></div>
  <div class="fila"><span>Tarifa:</span><span>${esc(ticket.tarifaNombre)}</span></div>
  <hr>
  <div class="fila"><span>Valor calculado</span><span>${f.dinero(pago.subtotal)}</span></div>
  ${pago.valorDescuento > 0 ? `<div class="fila"><span>Descuento ${esc(pago.descuentoNombre)}</span><span>-${f.dinero(pago.valorDescuento)}</span></div>` : ''}
  <div class="fila total"><span>TOTAL</span><span>${f.dinero(pago.total)}</span></div>
  <hr>
  ${formas || '<div class="c pequeno">Sin valor a pagar</div>'}
  <hr>
  <div class="pequeno">Caja ${esc(pago.cajaNumero)} · Cajero ${esc(pago.usuario)}</div>
  ${e.pie ? `<div class="c pequeno">${esc(e.pie)}</div>` : ''}
  <div class="c">¡Gracias por su visita!</div>`);
  }

  imprimirCierre(datos: CajaDetalle, movimientos: MovimientoCaja[] = []): void {
    this.imprimirHtml(this.htmlCierre(datos, movimientos));
  }

  /** Reporte de cierre (o de corte, si la caja sigue abierta) con totales, arqueo y movimientos manuales. */
  htmlCierre({ caja, resumen: r, cierre, encabezado: e }: CajaDetalle, movimientos: MovimientoCaja[] = []): string {
    const f = formateadores(e);
    const linea = (texto: string, valor: number, clase = '') =>
      `<div class="fila ${clase}"><span>${texto}</span><span>${f.dinero(valor)}</span></div>`;
    const manuales = movimientos.filter((m) => m.tipo !== 'INGRESO_COBRO');
    const arqueo = cierre?.detalleArqueo
      ? Object.entries(cierre.detalleArqueo).sort((a, b) => Number(b[0]) - Number(a[0])).map(([d, n]) =>
        `<div class="fila pequeno"><span>${n} × ${f.dinero(Number(d))}</span><span>${f.dinero(Number(d) * n)}</span></div>`).join('')
      : '';
    return documento(e, `Cierre ${caja.numero}`, `
  <div class="c b">${cierre ? 'CIERRE DE CAJA' : 'CORTE DE CAJA (ABIERTA)'}</div>
  <div class="c numero">${esc(caja.numero)}</div>
  <div class="fila"><span>Cajero:</span><span class="b">${esc(caja.usuarioNombre)}</span></div>
  <div class="fila"><span>Apertura:</span><span>${f.fechaHora(caja.fechaApertura)}</span></div>
  <div class="fila"><span>Cierre:</span><span>${cierre ? f.fechaHora(cierre.fechaCierre) : f.fechaHora(new Date().toISOString())}</span></div>
  <hr>
  ${linea('Saldo inicial', r.saldoInicial)}
  ${linea('Cobros en efectivo', r.totalEfectivo)}
  ${linea('Cobros con tarjeta', r.totalTarjeta)}
  ${linea('Cobros por transferencia', r.totalTransferencia)}
  ${r.totalOtros ? linea('Cobros otros medios', r.totalOtros) : ''}
  ${linea('Total cobrado', r.totalCobrado, 'b')}
  <div class="pequeno">${r.cantidadPagos} cobro(s)</div>
  <hr>
  ${linea('Ingresos manuales', r.totalIngresosManuales)}
  ${linea('Egresos', -r.totalEgresos)}
  ${linea('Gastos operativos', -r.totalGastos)}
  ${linea('Retiros', -r.totalRetiros)}
  ${linea('Ajustes', r.totalAjustes)}
  <hr>
  ${linea('EFECTIVO ESPERADO', r.saldoEsperado, 'total')}
  ${cierre ? `
  ${linea('Efectivo contado', cierre.saldoDeclarado, 'b')}
  ${arqueo}
  ${linea(cierre.diferencia === 0 ? 'Diferencia' : cierre.diferencia > 0 ? 'SOBRANTE' : 'FALTANTE', cierre.diferencia, 'total')}
  ${cierre.observaciones ? `<div class="pequeno">Obs.: ${esc(cierre.observaciones)}</div>` : ''}
  ${cierre.supervisadoPor ? `<div class="pequeno">Supervisó: ${esc(cierre.supervisadoPor)}</div>` : ''}` : ''}
  ${manuales.length ? `<hr><div class="b">Movimientos manuales</div>${manuales.map((m) => `
  <div class="fila pequeno"><span>${f.hora(m.fecha)} ${esc(TIPOS_MOVIMIENTO[m.tipo])}</span>
    <span>${m.naturaleza === 'SALIDA' ? '-' : ''}${f.dinero(m.monto)}</span></div>
  <div class="pequeno">${esc(m.concepto)}${m.autorizadoPor ? ' (aut. ' + esc(m.autorizadoPor) + ')' : ''}</div>`).join('')}` : ''}
  <br><br>
  <div class="firma">Firma cajero</div>
  <br><br>
  <div class="firma">Firma supervisor</div>`);
  }

  private codigoBarras(valor: string): string {
    const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
    JsBarcode(svg, valor, { format: 'CODE128', displayValue: false, height: 50, margin: 0, width: 2 });
    return svg.outerHTML;
  }

  /** Imprime un documento HTML en un iframe oculto, esperando a que carguen las imágenes. */
  imprimirHtml(html: string): void {
    const iframe = document.createElement('iframe');
    iframe.setAttribute('aria-hidden', 'true');
    iframe.style.cssText = 'position:fixed;right:0;bottom:0;width:0;height:0;border:0;visibility:hidden';
    document.body.appendChild(iframe);
    const doc = iframe.contentDocument!;
    doc.open();
    doc.write(html);
    doc.close();
    const imagenes = Array.from(doc.images).map((img) =>
      img.complete ? Promise.resolve() : new Promise<void>((ok) => { img.onload = img.onerror = () => ok(); }));
    Promise.all(imagenes).then(() => {
      iframe.contentWindow!.focus();
      iframe.contentWindow!.print();
      setTimeout(() => iframe.remove(), 1000);
    });
  }
}

function esc(texto: string | null | undefined): string {
  return (texto ?? '').replace(/[&<>"']/g, (c) =>
    ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]!);
}

function formateadores(e: EncabezadoImpresion) {
  const dinero = new Intl.NumberFormat('es-EC', { style: 'currency', currency: e.moneda || 'USD' });
  const fechaHora = new Intl.DateTimeFormat('es-EC', { timeZone: e.zonaHoraria, dateStyle: 'short', timeStyle: 'short' });
  const hora = new Intl.DateTimeFormat('es-EC', { timeZone: e.zonaHoraria, timeStyle: 'short' });
  return {
    dinero: (v: number) => dinero.format(v),
    fechaHora: (iso: string) => fechaHora.format(new Date(iso)),
    hora: (iso: string) => hora.format(new Date(iso)),
  };
}

function duracion(minutos: number): string {
  const d = Math.floor(minutos / 1440);
  const h = Math.floor((minutos % 1440) / 60);
  const m = minutos % 60;
  return d > 0 ? `${d} d ${h} h ${m} min` : h > 0 ? `${h} h ${m} min` : `${m} min`;
}

/** Documento térmico con el encabezado del parqueadero. */
function documento(e: EncabezadoImpresion, titulo: string, cuerpo: string): string {
  const ancho = e.anchoMm === 58 ? 48 : 72;
  return `<!DOCTYPE html><html lang="es"><head><meta charset="utf-8"><title>${esc(titulo)}</title>
<style>
  @page { size: ${e.anchoMm}mm auto; margin: 0; }
  * { box-sizing: border-box; }
  body { margin: 0; padding: 3mm ${(e.anchoMm - ancho) / 2}mm; width: ${e.anchoMm}mm;
    font: ${e.anchoMm === 58 ? 10 : 12}px/1.35 'DejaVu Sans Mono', 'Courier New', monospace; color: #000; }
  .c { text-align: center; } .b { font-weight: 700; }
  .logo { max-width: 60%; max-height: 20mm; display: block; margin: 0 auto 2mm; }
  .titulo { font-size: 1.25em; font-weight: 700; }
  .numero { font-size: 1.4em; font-weight: 700; margin: 1mm 0; }
  .anulado { font-size: 1.4em; font-weight: 700; border: 2px solid #000; margin: 1mm 0; }
  hr { border: 0; border-top: 1px dashed #000; margin: 2mm 0; }
  .fila { display: flex; justify-content: space-between; gap: 2mm; }
  .total { font-size: 1.25em; font-weight: 700; }
  .pequeno { font-size: 0.85em; }
  .firma { border-top: 1px solid #000; text-align: center; margin: 0 6mm; font-size: 0.85em; }
</style></head><body>
  ${e.mostrarLogo && e.logoUrl ? `<img class="logo" src="${esc(e.logoUrl)}" alt="">` : ''}
  <div class="c titulo">${esc(e.nombre)}</div>
  ${e.ruc ? `<div class="c pequeno">RUC ${esc(e.ruc)}</div>` : ''}
  <div class="c pequeno">${esc(e.direccion)}</div>
  ${e.telefono ? `<div class="c pequeno">Tel. ${esc(e.telefono)}</div>` : ''}
  <hr>${cuerpo}
</body></html>`;
}
