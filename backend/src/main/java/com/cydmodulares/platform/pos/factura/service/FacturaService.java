package com.cydmodulares.platform.pos.factura.service;

import com.cydmodulares.platform.pos.venta.model.DetalleVenta;
import com.cydmodulares.platform.pos.venta.model.Venta;
import com.cydmodulares.platform.pos.venta.repository.VentaRepository;
import com.cydmodulares.platform.shared.error.NotFoundException;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Service
public class FacturaService {

    private static final Locale LOCALE_CO = new Locale("es", "CO");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final VentaRepository ventaRepository;

    public FacturaService(VentaRepository ventaRepository) {
        this.ventaRepository = ventaRepository;
    }

    @Transactional(readOnly = true)
    public byte[] generar(Long ventaId) {
        Venta venta = ventaRepository.findById(ventaId)
                .orElseThrow(() -> new NotFoundException("Venta no encontrada"));

        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        Document documento = new Document();
        try {
            PdfWriter.getInstance(documento, salida);
            documento.open();
            escribirCabecera(documento, venta);
            escribirCliente(documento, venta);
            escribirDetalle(documento, venta);
            escribirTotales(documento, venta);
            escribirPie(documento, venta);
        } catch (DocumentException ex) {
            throw new IllegalStateException("No se pudo generar la factura", ex);
        } finally {
            documento.close();
        }

        try {
            salida.flush();
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo cerrar la factura", ex);
        }
        return salida.toByteArray();
    }

    private void escribirCabecera(Document documento, Venta venta) throws DocumentException {
        Font titulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18);
        Font subtitulo = FontFactory.getFont(FontFactory.HELVETICA, 10);
        Font etiqueta = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);

        Paragraph comercio = new Paragraph("CYD MODULARES", titulo);
        comercio.setAlignment(Element.ALIGN_CENTER);
        documento.add(comercio);

        Paragraph datos = new Paragraph(
                "NIT 901290432-1 · Armenia, Quindío\nMuebles modulares a la medida",
                subtitulo);
        datos.setAlignment(Element.ALIGN_CENTER);
        datos.setSpacingAfter(12f);
        documento.add(datos);

        Paragraph factura = new Paragraph("FACTURA DE VENTA N° " + venta.getCodigo(), etiqueta);
        factura.setAlignment(Element.ALIGN_CENTER);
        factura.setSpacingAfter(4f);
        documento.add(factura);

        Paragraph fecha = new Paragraph("Emitida: " + venta.getFecha().format(FECHA), subtitulo);
        fecha.setAlignment(Element.ALIGN_CENTER);
        fecha.setSpacingAfter(16f);
        documento.add(fecha);
    }

    private void escribirCliente(Document documento, Venta venta) throws DocumentException {
        Font normal = FontFactory.getFont(FontFactory.HELVETICA, 10);
        Font negrita = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);

        PdfPTable tabla = new PdfPTable(2);
        tabla.setWidthPercentage(100f);
        tabla.setWidths(new float[] { 1f, 1f });
        tabla.setSpacingAfter(14f);

        tabla.addCell(celda("Cliente", negrita, true));
        tabla.addCell(celda(venta.getCliente().getNombre(), normal, true));
        tabla.addCell(celda("Documento", negrita, true));
        tabla.addCell(celda(venta.getCliente().getDocumento(), normal, true));
        tabla.addCell(celda("Correo", negrita, true));
        tabla.addCell(celda(venta.getCliente().getEmail(), normal, true));
        tabla.addCell(celda("Vendedor", negrita, true));
        tabla.addCell(celda(venta.getVendedor().getNombre(), normal, true));
        tabla.addCell(celda("Método de pago", negrita, true));
        tabla.addCell(celda(venta.getMetodoPago(), normal, true));
        tabla.addCell(celda("Estado", negrita, true));
        tabla.addCell(celda(venta.getEstado().name(), normal, true));

        documento.add(tabla);
    }

    private void escribirDetalle(Document documento, Venta venta) throws DocumentException {
        Font encabezado = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9);
        Font normal = FontFactory.getFont(FontFactory.HELVETICA, 9);

        PdfPTable tabla = new PdfPTable(5);
        tabla.setWidthPercentage(100f);
        tabla.setWidths(new float[] { 1.1f, 3.2f, 0.9f, 1.4f, 1.4f });
        tabla.setSpacingAfter(12f);

        tabla.addCell(celda("Código", encabezado, false));
        tabla.addCell(celda("Descripción", encabezado, false));
        tabla.addCell(celda("Cant.", encabezado, false));
        tabla.addCell(celda("Precio unit.", encabezado, false));
        tabla.addCell(celda("Subtotal", encabezado, false));

        for (DetalleVenta detalle : venta.getDetalles()) {
            tabla.addCell(celda(detalle.getProducto().getCodigo(), normal, false));
            tabla.addCell(celda(detalle.getProducto().getDescripcion(), normal, false));
            tabla.addCell(celda(String.valueOf(detalle.getCantidad()), normal, false));
            tabla.addCell(celda(moneda(detalle.getPrecioUnitario()), normal, false));
            tabla.addCell(celda(moneda(detalle.getSubtotal()), normal, false));
        }

        documento.add(tabla);
    }

    private void escribirTotales(Document documento, Venta venta) throws DocumentException {
        Font normal = FontFactory.getFont(FontFactory.HELVETICA, 10);
        Font total = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);

        PdfPTable tabla = new PdfPTable(2);
        tabla.setWidthPercentage(45f);
        tabla.setHorizontalAlignment(Element.ALIGN_RIGHT);
        tabla.setWidths(new float[] { 1.4f, 1f });
        tabla.setSpacingAfter(18f);

        tabla.addCell(celda("Neto", normal, false));
        tabla.addCell(celda(moneda(venta.getNeto()), normal, false));
        tabla.addCell(celda("Impuesto (" + venta.getPorcentajeImpuesto() + "%)", normal, false));
        tabla.addCell(celda(moneda(venta.getImpuesto()), normal, false));
        tabla.addCell(celda("Total", total, false));
        tabla.addCell(celda(moneda(venta.getTotal()), total, false));

        documento.add(tabla);
    }

    private void escribirPie(Document documento, Venta venta) throws DocumentException {
        Font pie = FontFactory.getFont(FontFactory.HELVETICA, 8);
        Paragraph nota = new Paragraph(
                "Documento interno generado por la plataforma CYD Modulares. "
                        + "No constituye facturación electrónica ante la DIAN.\n"
                        + "Venta #" + venta.getCodigo() + " · " + venta.getFecha().format(FECHA),
                pie);
        nota.setAlignment(Element.ALIGN_CENTER);
        documento.add(nota);
    }

    private PdfPCell celda(String texto, Font fuente, boolean conBorde) {
        PdfPCell celda = new PdfPCell(new Phrase(texto, fuente));
        celda.setBorder(conBorde ? PdfPCell.BOX : PdfPCell.NO_BORDER);
        celda.setPadding(4f);
        return celda;
    }

    private String moneda(BigDecimal valor) {
        NumberFormat formato = NumberFormat.getCurrencyInstance(LOCALE_CO);
        formato.setMaximumFractionDigits(0);
        return formato.format(valor);
    }
}
