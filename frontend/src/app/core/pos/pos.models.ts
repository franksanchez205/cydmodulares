export interface Categoria {
  id: number;
  nombre: string;
  productos: number;
  fechaCreacion: string;
}

export interface Producto {
  id: number;
  codigo: string;
  descripcion: string;
  imagen: string | null;
  stock: number;
  precioCompra: number;
  precioVenta: number;
  margen: number;
  ventas: number;
  categoriaId: number;
  categoria: string;
  fechaCreacion: string;
}

export interface Cliente {
  id: number;
  nombre: string;
  documento: string;
  email: string;
  telefono: string;
  direccion: string;
  fechaNacimiento: string;
  compras: number;
  ultimaCompra: string | null;
  fechaCreacion: string;
}

export interface DetalleVenta {
  productoId: number;
  codigo: string;
  descripcion: string;
  cantidad: number;
  precioUnitario: number;
  subtotal: number;
}

export type EstadoVenta = 'CONFIRMADA' | 'ANULADA';

export interface Venta {
  id: number;
  codigo: number;
  clienteId: number;
  cliente: string;
  documento: string;
  vendedorId: number;
  vendedor: string;
  porcentajeImpuesto: number;
  neto: number;
  impuesto: number;
  total: number;
  metodoPago: string;
  estado: EstadoVenta;
  fecha: string;
  detalles: DetalleVenta[];
}
