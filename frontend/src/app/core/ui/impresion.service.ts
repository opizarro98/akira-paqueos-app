import { Injectable } from '@angular/core';
import JsBarcode from 'jsbarcode';
import QRCode from 'qrcode';
import { ImpresionTicket } from '../api/tickets.api';

/**
 * Impresión de tickets en impresoras térmicas de 58 u 80 mm.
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
