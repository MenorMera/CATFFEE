package catffee.repositorio;

import catffee.util.ConexionBD;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Consultas reales de reportes para CATFFEE.
 * Usa el conector central ConexionBD del proyecto. No descarta filas por el
 * indicador "confirmada": los reportes muestran todos los registros guardados.
 */
public final class ReportesRepositorio {

    private static final Locale LOCALE_CO = new Locale.Builder().setLanguage("es").setRegion("CO").build();
    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter FORMATO_DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private ReportesRepositorio() {
    }

    public static String generar(String tipo, LocalDate desde, LocalDate hastaExclusiva)
            throws SQLException {
        try (Connection conexion = ConexionBD.obtenerConexion()) {
            Map<String, String> nombres = new HashMap<String, String>();
            if ("Ventas".equalsIgnoreCase(tipo)) {
                return generarVentas(conexion, desde, hastaExclusiva, nombres);
            }
            if ("Compras y costos".equalsIgnoreCase(tipo)) {
                return generarCompras(conexion, desde, hastaExclusiva, nombres);
            }
            if ("Inventario y consumo".equalsIgnoreCase(tipo)) {
                return generarInventario(conexion, desde, hastaExclusiva, nombres);
            }
            throw new SQLException("Tipo de reporte no reconocido: " + tipo);
        }
    }

    // -----------------------------------------------------------------
    // VENTAS: se separan ventas con cliente registrado y sin cliente.
    // -----------------------------------------------------------------

    private static String generarVentas(Connection cn, LocalDate desde,
            LocalDate hasta, Map<String, String> nombres) throws SQLException {
        StringBuilder sb = new StringBuilder();
        encabezado(sb, "VENTAS", desde, hasta);
        sb.append("Se muestran todos los registros guardados en la tabla venta.\n");
        sb.append("El reporte no excluye filas por el valor de confirmada.\n\n");

        StringBuilder sql = new StringBuilder(
                "SELECT id, fecha, cliente_id, empleado_id, total "
                + "FROM venta WHERE 1 = 1");
        agregarRango(sql, desde, hasta, "fecha");
        sql.append(" ORDER BY fecha DESC, id DESC");

        List<VentaFila> ventas = new ArrayList<VentaFila>();
        BigDecimal totalGeneral = BigDecimal.ZERO;
        try (PreparedStatement ps = cn.prepareStatement(sql.toString())) {
            asignarRango(ps, desde, hasta, 1);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long clienteId = rs.getLong("cliente_id");
                    Long cliente = rs.wasNull() ? null : Long.valueOf(clienteId);
                    long empleadoId = rs.getLong("empleado_id");
                    Long empleado = rs.wasNull() ? null : Long.valueOf(empleadoId);
                    VentaFila fila = new VentaFila(
                            rs.getLong("id"), rs.getTimestamp("fecha"), cliente,
                            empleado, decimal(rs, "total"));
                    ventas.add(fila);
                    totalGeneral = totalGeneral.add(fila.total);
                }
            }
        }

        List<VentaFila> ventasCliente = new ArrayList<VentaFila>();
        List<VentaFila> ventasSinCliente = new ArrayList<VentaFila>();
        for (VentaFila venta : ventas) {
            if (venta.clienteId == null) {
                ventasSinCliente.add(venta);
            } else {
                ventasCliente.add(venta);
            }
        }

        sb.append("VENTAS A CLIENTES REGISTRADOS\n");
        appendVentas(sb, cn, ventasCliente, nombres);
        resumen(sb, ventasCliente.size(), sumarVentas(ventasCliente), "TOTAL VENTAS A CLIENTES");

        sb.append("\nVENTAS SIN CLIENTE ASOCIADO / MOSTRADOR\n");
        appendVentas(sb, cn, ventasSinCliente, nombres);
        resumen(sb, ventasSinCliente.size(), sumarVentas(ventasSinCliente), "TOTAL VENTAS SIN CLIENTE");

        sb.append("\nRESUMEN GENERAL DE VENTAS\n");
        resumen(sb, ventas.size(), totalGeneral, "TOTAL VENDIDO");
        sb.append("Registros existentes en venta: ").append(contarFilas(cn, "venta")).append('\n');
        sb.append("Base de datos consultada: ").append(nombreBase(cn)).append('\n');
        if (ventas.isEmpty()) {
            sb.append("\nNo hay ventas dentro del período seleccionado. ");
            sb.append("Comprueba el filtro de fechas si el conteo total es mayor que cero.\n");
        }
        return sb.toString();
    }

    private static void appendVentas(StringBuilder sb, Connection cn,
            List<VentaFila> ventas, Map<String, String> nombres) throws SQLException {
        sb.append(String.format("%-9s | %-17s | %-28s | %-22s | %15s%n",
                "VENTA", "FECHA", "CLIENTE", "EMPLEADO", "TOTAL"));
        sb.append(repetir('-', 105)).append('\n');
        for (VentaFila venta : ventas) {
            String cliente = venta.clienteId == null ? "Mostrador"
                    : nombreEntidad(cn, "cliente", venta.clienteId, nombres);
            String empleado = venta.empleadoId == null ? "No asignado"
                    : nombreEntidad(cn, "empleado", venta.empleadoId, nombres);
            sb.append(String.format("%-9d | %-17s | %-28s | %-22s | %15s%n",
                    venta.id, fecha(venta.fecha), recortar(cliente, 28),
                    recortar(empleado, 22), dinero(venta.total)));

            List<DetalleFila> detalles = detallesVenta(cn, venta.id);
            for (DetalleFila detalle : detalles) {
                String producto = nombreEntidad(cn, "producto", detalle.entidadId, nombres);
                BigDecimal subtotal = detalle.cantidad.multiply(detalle.precioUnitario);
                sb.append(String.format("    • %-34s Cant.: %9s  Unit.: %13s  Subtotal: %13s%n",
                        recortar(producto, 34), cantidad(detalle.cantidad),
                        dinero(detalle.precioUnitario), dinero(subtotal)));
            }
        }
        if (ventas.isEmpty()) {
            sb.append("(Sin registros en esta sección.)\n");
        }
    }

    private static List<DetalleFila> detallesVenta(Connection cn, long ventaId)
            throws SQLException {
        List<DetalleFila> detalles = new ArrayList<DetalleFila>();
        String sql = "SELECT producto_id, cantidad, precio_unitario "
                + "FROM detalle_venta WHERE venta_id = ? ORDER BY producto_id";
        try (PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setLong(1, ventaId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    detalles.add(new DetalleFila(rs.getLong("producto_id"),
                            decimal(rs, "cantidad"), decimal(rs, "precio_unitario")));
                }
            }
        }
        return detalles;
    }

    // -----------------------------------------------------------------
    // COMPRAS Y COSTOS.
    // -----------------------------------------------------------------

    private static String generarCompras(Connection cn, LocalDate desde,
            LocalDate hasta, Map<String, String> nombres) throws SQLException {
        StringBuilder sb = new StringBuilder();
        encabezado(sb, "COMPRAS Y COSTOS", desde, hasta);
        sb.append("Se muestran todos los registros guardados en la tabla compra.\n");
        sb.append("El reporte no excluye filas por el valor de confirmada.\n\n");

        StringBuilder sql = new StringBuilder(
                "SELECT id, fecha, proveedor_id, empleado_id, total "
                + "FROM compra WHERE 1 = 1");
        agregarRango(sql, desde, hasta, "fecha");
        sql.append(" ORDER BY fecha DESC, id DESC");

        int registros = 0;
        BigDecimal totalCompras = BigDecimal.ZERO;
        try (PreparedStatement ps = cn.prepareStatement(sql.toString())) {
            asignarRango(ps, desde, hasta, 1);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long compraId = rs.getLong("id");
                    Timestamp fecha = rs.getTimestamp("fecha");
                    long proveedorId = rs.getLong("proveedor_id");
                    Long proveedor = rs.wasNull() ? null : Long.valueOf(proveedorId);
                    long empleadoId = rs.getLong("empleado_id");
                    Long empleado = rs.wasNull() ? null : Long.valueOf(empleadoId);
                    BigDecimal total = decimal(rs, "total");

                    String proveedorTexto = proveedor == null ? "No asignado"
                            : nombreEntidad(cn, "proveedor", proveedor.longValue(), nombres);
                    String empleadoTexto = empleado == null ? "No asignado"
                            : nombreEntidad(cn, "empleado", empleado.longValue(), nombres);

                    sb.append(String.format("COMPRA #%d | %s | Proveedor: %s | Empleado: %s | Total: %s%n",
                            compraId, fecha(fecha), recortar(proveedorTexto, 26),
                            recortar(empleadoTexto, 22), dinero(total)));
                    sb.append(String.format("  %-34s %12s %15s %15s%n",
                            "INSUMO", "CANTIDAD", "PRECIO UNIT.", "SUBTOTAL"));

                    List<DetalleFila> detalles = detallesCompra(cn, compraId);
                    for (DetalleFila detalle : detalles) {
                        String insumo = nombreEntidad(cn, "insumo", detalle.entidadId, nombres);
                        BigDecimal subtotal = detalle.cantidad.multiply(detalle.precioUnitario);
                        sb.append(String.format("  %-34s %12s %15s %15s%n",
                                recortar(insumo, 34), cantidad(detalle.cantidad),
                                dinero(detalle.precioUnitario), dinero(subtotal)));
                    }
                    if (detalles.isEmpty()) {
                        sb.append("  (La compra no tiene líneas de detalle.)\n");
                    }
                    sb.append('\n');
                    registros++;
                    totalCompras = totalCompras.add(total);
                }
            }
        }

        sb.append(repetir('=', 105)).append('\n');
        resumen(sb, registros, totalCompras, "TOTAL GASTADO EN COMPRAS");
        sb.append("Registros existentes en compra: ").append(contarFilas(cn, "compra")).append('\n');
        sb.append("Base de datos consultada: ").append(nombreBase(cn)).append('\n');
        if (registros == 0) {
            sb.append("\nNo hay compras dentro del período seleccionado. ");
            sb.append("Comprueba el filtro de fechas si el conteo total es mayor que cero.\n");
        }
        return sb.toString();
    }

    private static List<DetalleFila> detallesCompra(Connection cn, long compraId)
            throws SQLException {
        List<DetalleFila> detalles = new ArrayList<DetalleFila>();
        String sql = "SELECT insumo_id, cantidad, precio_unitario "
                + "FROM detalle_compra WHERE compra_id = ? ORDER BY insumo_id";
        try (PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setLong(1, compraId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    detalles.add(new DetalleFila(rs.getLong("insumo_id"),
                            decimal(rs, "cantidad"), decimal(rs, "precio_unitario")));
                }
            }
        }
        return detalles;
    }

    // -----------------------------------------------------------------
    // INVENTARIO ACTUAL Y CONSUMO CALCULADO DESDE RECETA x VENTA.
    // -----------------------------------------------------------------

    private static String generarInventario(Connection cn, LocalDate desde,
            LocalDate hasta, Map<String, String> nombres) throws SQLException {
        StringBuilder sb = new StringBuilder();
        encabezado(sb, "INVENTARIO Y CONSUMO", desde, hasta);
        sb.append("Existencias leídas directamente de insumo. El consumo se calcula "
                + "con todas las ventas × detalle_venta × receta.\n\n");

        sb.append("EXISTENCIAS ACTUALES\n");
        sb.append(String.format("%-30s | %12s | %12s | %12s | %-12s | %-12s | %10s | %-12s%n",
                "INSUMO", "STOCK", "MÍNIMO", "COSTO UNIT.", "UNID. COMPRA",
                "UNID. RECETA", "FACTOR", "ESTADO"));
        sb.append(repetir('-', 135)).append('\n');

        int cantidadInsumos = 0;
        // Mismas columnas de inventario que utiliza InsumoRepositorio.listar().
        String sqlStock = "SELECT id, descripcion, stock_actual, stock_minimo, precio_costo, "
                + "unidad_compra, unidad_receta, factor FROM insumo ORDER BY descripcion";
        try (PreparedStatement ps = cn.prepareStatement(sqlStock);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                long id = rs.getLong("id");
                BigDecimal stock = decimal(rs, "stock_actual");
                BigDecimal minimo = decimal(rs, "stock_minimo");
                BigDecimal costo = decimal(rs, "precio_costo");
                String unidadCompra = texto(rs, "unidad_compra");
                String unidadReceta = texto(rs, "unidad_receta");
                BigDecimal factor = decimal(rs, "factor");
                String estado = stock.compareTo(minimo) <= 0 ? "REABASTECER" : "Disponible";
                String nombre = rs.getString("descripcion");
                if (nombre == null || nombre.trim().isEmpty()) {
                    nombre = "Insumo #" + id;
                }
                sb.append(String.format("%-30s | %12s | %12s | %12s | %-12s | %-12s | %10s | %-12s%n",
                        recortar(nombre, 30), cantidad(stock), cantidad(minimo), dinero(costo),
                        recortar(unidadCompra, 12), recortar(unidadReceta, 12),
                        cantidad(factor), estado));
                cantidadInsumos++;
            }
        }
        if (cantidadInsumos == 0) {
            sb.append("(La consulta a insumo no devolvió filas.)\n");
        }
        sb.append("\nInsumos consultados: ").append(cantidadInsumos).append('\n');
        sb.append("Registros existentes en insumo: ").append(contarFilas(cn, "insumo")).append('\n');
        sb.append("Base de datos consultada: ").append(nombreBase(cn)).append("\n\n");

        sb.append("CONSUMO DE INSUMOS EN EL PERÍODO\n");
        sb.append(String.format("%-34s | %18s | %-18s%n",
                "INSUMO", "CANTIDAD CONSUMIDA", "UNIDAD DE RECETA"));
        sb.append(repetir('-', 80)).append('\n');

        StringBuilder sqlConsumo = new StringBuilder(
                "SELECT r.insumo_id, SUM(dv.cantidad * r.cantidad) AS consumido "
                + "FROM venta v "
                + "INNER JOIN detalle_venta dv ON dv.venta_id = v.id "
                + "INNER JOIN receta r ON r.producto_id = dv.producto_id "
                + "WHERE 1 = 1");
        agregarRango(sqlConsumo, desde, hasta, "v.fecha");
        sqlConsumo.append(" GROUP BY r.insumo_id ORDER BY r.insumo_id");

        int filasConsumo = 0;
        BigDecimal consumoTotal = BigDecimal.ZERO;
        try (PreparedStatement ps = cn.prepareStatement(sqlConsumo.toString())) {
            asignarRango(ps, desde, hasta, 1);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long insumoId = rs.getLong("insumo_id");
                    BigDecimal consumido = decimal(rs, "consumido");
                    String nombre = nombreEntidad(cn, "insumo", insumoId, nombres);
                    String unidad = obtenerUnidadReceta(cn, insumoId);
                    sb.append(String.format("%-34s | %18s | %-18s%n",
                            recortar(nombre, 34), cantidad(consumido), recortar(unidad, 18)));
                    consumoTotal = consumoTotal.add(consumido);
                    filasConsumo++;
                }
            }
        } catch (SQLException ex) {
            sb.append("No se pudo calcular el consumo desde receta: ")
                    .append(ex.getMessage()).append('\n');
            sb.append("Verifica que exista receta(producto_id, insumo_id, cantidad).\n");
        }

        if (filasConsumo == 0) {
            sb.append("(No hay consumo asociado a ventas y recetas en el período.)\n");
        }
        sb.append("\nInsumos con consumo: ").append(filasConsumo)
                .append(" | Suma de cantidades (puede mezclar unidades): ")
                .append(cantidad(consumoTotal)).append('\n');
        sb.append("\nNota: el consumo histórico se reconstruye desde las recetas actuales. "
                + "Si una receta cambió después de una venta, el cálculo histórico puede diferir "
                + "de la cantidad realmente descontada en ese momento.\n");
        return sb.toString();
    }

    private static String obtenerUnidadReceta(Connection cn, long insumoId) {
        String sql = "SELECT unidad_receta FROM insumo WHERE id = ? LIMIT 1";
        try (PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setLong(1, insumoId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return texto(rs, "unidad_receta");
                }
            }
        } catch (SQLException ex) {
            // El nombre y la cantidad de consumo permanecen disponibles.
        }
        return "-";
    }

    // -----------------------------------------------------------------
    // UTILIDADES JDBC Y FORMATO.
    // -----------------------------------------------------------------

    private static String nombreEntidad(Connection cn, String tabla, long id,
            Map<String, String> cache) {
        String clave = tabla + "#" + id;
        if (cache.containsKey(clave)) {
            return cache.get(clave);
        }

        String resultado = tabla + " #" + id;
        // Los nombres de tabla son constantes internas, no proceden del usuario.
        String sql = "SELECT * FROM `" + tabla + "` WHERE `id` = ? LIMIT 1";
        try (PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    ResultSetMetaData md = rs.getMetaData();
                    String nombre = primerValor(rs, md, new String[]{
                        "nombre", "nombres", "nombre_completo", "razon_social",
                        "nombre_cliente", "nombre_producto", "nombre_insumo",
                        "nombre_proveedor", "descripcion", "producto", "insumo",
                        "proveedor", "cliente", "empleado"
                    });
                    String apellido = primerValor(rs, md, new String[]{
                        "apellido", "apellidos", "segundo_nombre"
                    });
                    if (!nombre.isEmpty() && !apellido.isEmpty()
                            && !nombre.toLowerCase(LOCALE_CO).contains(apellido.toLowerCase(LOCALE_CO))) {
                        nombre = nombre + " " + apellido;
                    }
                    if (!nombre.isEmpty()) {
                        resultado = nombre;
                    }
                }
            }
        } catch (SQLException ex) {
            // Si una tabla usa otra estructura, el ID sigue identificando el registro.
        }
        cache.put(clave, resultado);
        return resultado;
    }

    private static String primerValor(ResultSet rs, ResultSetMetaData md,
            String[] candidatos) throws SQLException {
        for (String candidato : candidatos) {
            for (int i = 1; i <= md.getColumnCount(); i++) {
                if (candidato.equalsIgnoreCase(md.getColumnLabel(i))) {
                    String valor = rs.getString(i);
                    if (valor != null && !valor.trim().isEmpty()) {
                        return valor.trim();
                    }
                }
            }
        }
        return "";
    }

    private static void agregarRango(StringBuilder sql, LocalDate desde,
            LocalDate hasta, String columnaFecha) {
        if (desde != null) {
            sql.append(" AND ").append(columnaFecha).append(" >= ? AND ")
                    .append(columnaFecha).append(" < ?");
        }
    }

    private static long contarFilas(Connection cn, String tabla) {
        // tabla solo recibe nombres constantes definidos dentro de esta clase.
        String sql = "SELECT COUNT(*) FROM `" + tabla + "`";
        try (PreparedStatement ps = cn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getLong(1) : 0L;
        } catch (SQLException ex) {
            return -1L;
        }
    }

    private static String nombreBase(Connection cn) {
        try (PreparedStatement ps = cn.prepareStatement("SELECT DATABASE()");
                ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getString(1) : "desconocida";
        } catch (SQLException ex) {
            return "no disponible";
        }
    }

    private static void asignarRango(PreparedStatement ps, LocalDate desde,
            LocalDate hasta, int indice) throws SQLException {
        if (desde != null) {
            ps.setTimestamp(indice, Timestamp.valueOf(desde.atStartOfDay()));
            ps.setTimestamp(indice + 1, Timestamp.valueOf(hasta.atStartOfDay()));
        }
    }

    private static void encabezado(StringBuilder sb, String titulo,
            LocalDate desde, LocalDate hasta) {
        sb.append("CATFFEE | ").append(titulo).append('\n');
        sb.append(repetir('=', 105)).append('\n');
        if (desde == null) {
            sb.append("Período: Historial completo\n");
        } else {
            sb.append("Desde: ").append(FORMATO_DIA.format(desde))
                    .append(" | Hasta: ").append(FORMATO_DIA.format(hasta.minusDays(1)))
                    .append('\n');
        }
        sb.append("Generado: ").append(FORMATO_FECHA.format(LocalDateTime.now()))
                .append("\n").append(repetir('=', 105)).append("\n\n");
    }

    private static BigDecimal sumarVentas(List<VentaFila> ventas) {
        BigDecimal total = BigDecimal.ZERO;
        for (VentaFila venta : ventas) {
            total = total.add(venta.total);
        }
        return total;
    }

    private static void resumen(StringBuilder sb, int cantidad,
            BigDecimal total, String etiqueta) {
        sb.append("Registros: ").append(cantidad)
                .append(" | ").append(etiqueta).append(": ")
                .append(dinero(total)).append('\n');
    }

    private static BigDecimal decimal(ResultSet rs, String columna) throws SQLException {
        BigDecimal valor = rs.getBigDecimal(columna);
        return valor == null ? BigDecimal.ZERO : valor;
    }

    private static String texto(ResultSet rs, String columna) throws SQLException {
        String valor = rs.getString(columna);
        return valor == null ? "-" : valor;
    }

    private static String dinero(BigDecimal valor) {
        NumberFormat formato = NumberFormat.getCurrencyInstance(LOCALE_CO);
        formato.setMaximumFractionDigits(2);
        formato.setMinimumFractionDigits(0);
        return formato.format(valor == null ? BigDecimal.ZERO : valor);
    }

    private static String cantidad(BigDecimal valor) {
        NumberFormat formato = NumberFormat.getNumberInstance(LOCALE_CO);
        formato.setMaximumFractionDigits(4);
        formato.setMinimumFractionDigits(0);
        return formato.format(valor == null ? BigDecimal.ZERO : valor);
    }

    private static String fecha(Timestamp valor) {
        return valor == null ? "-" : FORMATO_FECHA.format(valor.toLocalDateTime());
    }

    private static String recortar(String valor, int maximo) {
        if (valor == null) {
            return "";
        }
        String limpio = valor.replace('\n', ' ').replace('\r', ' ').trim();
        if (limpio.length() <= maximo) {
            return limpio;
        }
        return limpio.substring(0, Math.max(0, maximo - 3)) + "...";
    }

    private static String repetir(char caracter, int veces) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < veces; i++) {
            sb.append(caracter);
        }
        return sb.toString();
    }

    private static final class VentaFila {
        private final long id;
        private final Timestamp fecha;
        private final Long clienteId;
        private final Long empleadoId;
        private final BigDecimal total;

        private VentaFila(long id, Timestamp fecha, Long clienteId,
                Long empleadoId, BigDecimal total) {
            this.id = id;
            this.fecha = fecha;
            this.clienteId = clienteId;
            this.empleadoId = empleadoId;
            this.total = total;
        }
    }

    private static final class DetalleFila {
        private final long entidadId;
        private final BigDecimal cantidad;
        private final BigDecimal precioUnitario;

        private DetalleFila(long entidadId, BigDecimal cantidad, BigDecimal precioUnitario) {
            this.entidadId = entidadId;
            this.cantidad = cantidad;
            this.precioUnitario = precioUnitario;
        }
    }
}
