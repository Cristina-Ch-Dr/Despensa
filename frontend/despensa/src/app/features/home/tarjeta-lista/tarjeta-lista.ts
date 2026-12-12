import { Component, computed, input, output } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ListaInicio } from '../../../core/models/lista';
import {
  eventoPasado,
  porcentajeComprado,
  textoCantidad,
  textoFechaEvento,
  textoProductos,
} from '../../grupos/textos-lista';

/**
 * Tarjeta grande de una lista en el inicio: su grupo, los primeros productos que quedan por comprar
 * y el botón para anclarla. Toda la tarjeta lleva a la página de la lista.
 */
@Component({
  imports: [RouterLink],
  selector: 'app-tarjeta-lista',
  styleUrls: ['../../grupos/listas-comun.css', './tarjeta-lista.css'],
  templateUrl: './tarjeta-lista.html',
  host: { '[attr.data-lista-id]': 'lista().listaId' },
})
export class TarjetaLista {
  readonly lista = input.required<ListaInicio>();
  /** Se está guardando el anclaje: el botón lo anuncia, pero no se desactiva para no perder el foco. */
  readonly anclando = input(false);
  readonly cambiarAnclaje = output<void>();

  protected readonly textoFecha = textoFechaEvento;
  protected readonly eventoPasado = eventoPasado;
  protected readonly textoProductos = textoProductos;
  protected readonly textoCantidad = textoCantidad;
  protected readonly porcentajeComprado = porcentajeComprado;

  /** Cuántos pendientes quedan fuera de la vista previa. */
  protected readonly restantes = computed(() => this.lista().productosPendientes - this.lista().vistaPrevia.length);
}
