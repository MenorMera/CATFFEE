package catffee.controlador;

import catffee.repositorio.ReportesRepositorio;
import catffee.vista.VentanaReportes;
import java.awt.Cursor;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import javax.swing.JOptionPane;
import javax.swing.SwingWorker;

/**
 * Controlador de la ventana de reportes de CATFFEE.
 * Conserva los puntos de entrada usados por el menú principal.
 */
public class ControladorReportes {

    private static VentanaReportes ventanaReportesInstance;

    private ControladorReportes() {
    }

    public static void abrirVentanaReportes() {
        if (ventanaReportesInstance == null || !ventanaReportesInstance.isDisplayable()) {
            ventanaReportesInstance = new VentanaReportes();
            inicializarVentanaReportes(ventanaReportesInstance);
        }

        ventanaReportesInstance.setVisible(true);
        ventanaReportesInstance.toFront();
        ventanaReportesInstance.requestFocus();

        if (ControladorCatffee.ventanaPrincipalInstance != null) {
            ControladorCatffee.ventanaPrincipalInstance.dispose();
        }
    }

    public static void inicializarVentanaReportes(final VentanaReportes ventana) {
        if (ventana == null) {
            return;
        }

        configurarTiposDeReporte(ventana);
        ventana.cmbFiltroPeriodo.setSelectedIndex(1); // Historial completo para mostrar todos los registros
        ventana.spnAnio.setValue(Integer.valueOf(LocalDate.now().getYear()));
        ventana.cmbMes.setSelectedIndex(LocalDate.now().getMonthValue() - 1);
        ventana.spnDia.setValue(Integer.valueOf(LocalDate.now().getDayOfMonth()));
        actualizarVisibilidadFiltros(ventana);
        actualizarTitulo(ventana);

        ventana.cmbFiltroPeriodo.addActionListener(e -> actualizarVisibilidadFiltros(ventana));
        ventana.cmbTipoReporte.addActionListener(e -> actualizarTitulo(ventana));

        ventana.btnGenerar.addActionListener(e -> generarReporte(ventana));
        // El botón Actualizar vuelve a ejecutar la consulta con los filtros actuales.
        ventana.btnCargar.addActionListener(e -> generarReporte(ventana));

        ventana.btnCancelar.addActionListener(e -> {
            ventana.dispose();
            if (ventana == ventanaReportesInstance) {
                ventanaReportesInstance = null;
            }
            ControladorCatffee.abrirVentanaPrincipal(ControladorCatffee.rolActual);
        });

        // Primera vista: ventas de todo el historial.
        generarReporte(ventana);
    }

    private static void configurarTiposDeReporte(VentanaReportes ventana) {
        ventana.cmbTipoReporte.removeAllItems();
        ventana.cmbTipoReporte.addItem("Ventas");

        if (esAdministradorActual()) {
            ventana.cmbTipoReporte.addItem("Compras y costos");
            ventana.cmbTipoReporte.addItem("Inventario y consumo");
            ventana.cmbTipoReporte.setEnabled(true);
        } else {
            // Los demás perfiles solo pueden consultar ventas.
            ventana.cmbTipoReporte.setEnabled(false);
        }
        ventana.cmbTipoReporte.setSelectedIndex(0);
    }

    private static boolean esAdministradorActual() {
        String rol = String.valueOf(ControladorCatffee.rolActual).toLowerCase(Locale.ROOT);
        return rol.contains("admin");
    }

    private static void actualizarTitulo(VentanaReportes ventana) {
        Object seleccionado = ventana.cmbTipoReporte.getSelectedItem();
        String tipo = seleccionado == null ? "Reportes" : seleccionado.toString();
        ventana.lbl.setText("Reporte de " + tipo);
    }

    private static void actualizarVisibilidadFiltros(VentanaReportes ventana) {
        int seleccion = ventana.cmbFiltroPeriodo.getSelectedIndex();
        boolean mostrarAnio = seleccion == 2 || seleccion == 3 || seleccion == 4;
        boolean mostrarMes = seleccion == 3 || seleccion == 4;
        boolean mostrarDia = seleccion == 4;

        ventana.lblAnio.setVisible(mostrarAnio);
        ventana.spnAnio.setVisible(mostrarAnio);
        ventana.lblMes.setVisible(mostrarMes);
        ventana.cmbMes.setVisible(mostrarMes);
        ventana.lblDia.setVisible(mostrarDia);
        ventana.spnDia.setVisible(mostrarDia);
        ventana.revalidate();
        ventana.repaint();
    }

    private static void generarReporte(final VentanaReportes ventana) {
        if (ventana == null) {
            return;
        }

        final String tipo = String.valueOf(ventana.cmbTipoReporte.getSelectedItem());
        if (!"Ventas".equalsIgnoreCase(tipo) && !esAdministradorActual()) {
            JOptionPane.showMessageDialog(ventana,
                    "Compras e inventario están disponibles únicamente para el administrador.",
                    "Acceso restringido", JOptionPane.WARNING_MESSAGE);
            ventana.cmbTipoReporte.setSelectedItem("Ventas");
            return;
        }

        final LocalDate[] rango;
        try {
            rango = calcularRango(ventana);
        } catch (DateTimeException ex) {
            JOptionPane.showMessageDialog(ventana,
                    "La fecha seleccionada no es válida. Revisa el año, mes y día.",
                    "Fecha incorrecta", JOptionPane.WARNING_MESSAGE);
            return;
        }

        ventana.txtReporte.setText("Consultando la base de datos de CATFFEE...\n");
        ventana.lblEstado.setText("Consultando MySQL...");
        ventana.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        ventana.btnGenerar.setEnabled(false);
        ventana.btnCargar.setEnabled(false);

        SwingWorker<String, Void> trabajador = new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws Exception {
                return ReportesRepositorio.generar(tipo, rango[0], rango[1]);
            }

            @Override
            protected void done() {
                try {
                    ventana.txtReporte.setText(get());
                    ventana.txtReporte.setCaretPosition(0);
                    ventana.lblEstado.setText("Reporte actualizado correctamente");
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    ventana.txtReporte.setText("La consulta fue interrumpida.");
                    ventana.lblEstado.setText("Consulta interrumpida");
                } catch (ExecutionException ex) {
                    Throwable causa = ex.getCause() == null ? ex : ex.getCause();
                    String detalle = causa.getMessage() == null
                            ? "Error sin descripción." : causa.getMessage();
                    ventana.txtReporte.setText(
                            "NO SE PUDO GENERAR EL REPORTE\n"
                            + "========================================\n\n"
                            + causa.getClass().getSimpleName() + ": " + detalle + "\n\n"
                            + "Comprueba que MySQL esté iniciado, que la base de datos esté disponible, "
                            + "que ConexionBD.obtenerConexion() funcione y que el proyecto tenga "
                            + "el conector JDBC de MySQL.");
                    ventana.lblEstado.setText("Error al consultar MySQL");
                } finally {
                    ventana.setCursor(Cursor.getDefaultCursor());
                    ventana.btnGenerar.setEnabled(true);
                    ventana.btnCargar.setEnabled(true);
                }
            }
        };
        trabajador.execute();
    }

    /** Devuelve {fecha inicial incluida, fecha final excluida}. */
    private static LocalDate[] calcularRango(VentanaReportes ventana) {
        int filtro = ventana.cmbFiltroPeriodo.getSelectedIndex();
        int anio = ((Number) ventana.spnAnio.getValue()).intValue();
        int mes = ventana.cmbMes.getSelectedIndex() + 1;
        int dia = ((Number) ventana.spnDia.getValue()).intValue();

        LocalDate inicio;
        LocalDate fin;
        switch (filtro) {
            case 0: // Mes actual
                inicio = LocalDate.now().withDayOfMonth(1);
                fin = inicio.plusMonths(1);
                break;
            case 1: // Historial completo
                return new LocalDate[]{null, null};
            case 2: // Año específico
                inicio = LocalDate.of(anio, 1, 1);
                fin = inicio.plusYears(1);
                break;
            case 3: // Mes específico
                inicio = LocalDate.of(anio, mes, 1);
                fin = inicio.plusMonths(1);
                break;
            case 4: // Día específico
                inicio = LocalDate.of(anio, mes, dia);
                fin = inicio.plusDays(1);
                break;
            default:
                return new LocalDate[]{null, null};
        }
        return new LocalDate[]{inicio, fin};
    }
}
