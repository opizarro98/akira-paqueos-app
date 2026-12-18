import { MatPaginatorIntl } from '@angular/material/paginator';

export function paginadorEnEspanol(): MatPaginatorIntl {
  const intl = new MatPaginatorIntl();
  intl.itemsPerPageLabel = 'Filas por página';
  intl.nextPageLabel = 'Siguiente';
  intl.previousPageLabel = 'Anterior';
  intl.firstPageLabel = 'Primera página';
  intl.lastPageLabel = 'Última página';
  intl.getRangeLabel = (page, size, length) => {
    if (length === 0) {
      return '0 de 0';
    }
    const inicio = page * size;
    const fin = Math.min(inicio + size, length);
    return `${inicio + 1} – ${fin} de ${length}`;
  };
  return intl;
}
